package io.github.vedantjoshi23.kairos.erasure

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** One kind of data Kairos keeps on the phone, erased and confirmed as a unit (Law 6). */
enum class ErasurePart(val label: String) {
    TRIPS("trips, stops, notes, checklists and alarms"),
    SUMMARY("the last trip summary"),
    BOOT_RECORD("the restart record"),
    SETTINGS("settings"),
    CONSENT("location consent"),
    CRASH_REPORT("the crash report"),
    MAP_CACHE("saved map tiles"),
    APP_CACHE("temporary files"),
}

/** What the user asked for: the history alone, or everything. */
enum class ErasureScope(val parts: List<ErasurePart>) {
    TRIP_HISTORY(listOf(ErasurePart.TRIPS, ErasurePart.SUMMARY)),
    ALL_DATA(ErasurePart.entries.toList()),
}

sealed interface ErasureOutcome {
    /** Every part confirmed empty. The only outcome the UI may call "complete". */
    data object Done : ErasureOutcome

    /** A trip is running or armed: nothing was touched (Law 1). */
    data object Blocked : ErasureOutcome

    /** Some parts are not confirmed; the request stays pending and is retried on the next start. */
    data class Incomplete(val failed: List<ErasurePart>) : ErasureOutcome
}

/** The device's data stores, behind one confirmation each. [erase] is true only when the part is confirmed empty. */
interface ErasureTargets {
    /** A trip is running, or armed and waiting to resume. */
    suspend fun tripArmed(): Boolean

    suspend fun erase(part: ErasurePart): Boolean
}

/** The persisted request (FEAT-LOCAL-ERASURE §3): written before any deletion, cleared after the last confirmation. */
interface PendingErasure {
    fun read(): ErasureScope?

    fun write(scope: ErasureScope)

    fun clear()
}

/**
 * Local erasure (Law 6; FEAT-LOCAL-ERASURE v1.0.1 §3): persist the request, delete every part,
 * confirm each, and clear the request only when all confirmed. A crash mid-erasure leaves the
 * request, and [resume] finishes it on the next start. A re-run changes nothing. It never runs
 * while a trip is armed (Law 1), so an armed trip is never half-deleted.
 */
class LocalErasure(
    private val targets: ErasureTargets,
    private val pending: PendingErasure,
    /** Told when a part throws, with no user data; it counts as not confirmed. */
    private val onPartFailed: (ErasurePart, Exception) -> Unit = { _, _ -> },
) {
    private val lock = Mutex()

    suspend fun run(scope: ErasureScope): ErasureOutcome = lock.withLock { runLocked(scope) }

    /** At start: finishes a pending request. Null when none; Blocked (request kept) while a trip is armed. */
    suspend fun resume(): ErasureOutcome? = lock.withLock { resumeLocked() }

    // Any failure must count as "not confirmed" and never as success; the cause goes to onPartFailed.
    @Suppress("TooGenericExceptionCaught")
    private suspend fun runLocked(scope: ErasureScope): ErasureOutcome {
        if (targets.tripArmed()) return ErasureOutcome.Blocked
        // A larger request still pending is finished too, not shrunk.
        val effective = if (pending.read() == ErasureScope.ALL_DATA) ErasureScope.ALL_DATA else scope
        // The request is on disk before any deletion starts; if it cannot be saved nothing is deleted.
        val saved = try {
            pending.write(effective)
            true
        } catch (e: Exception) {
            onPartFailed(effective.parts.first(), e)
            false
        }
        return if (saved) execute(effective) else ErasureOutcome.Incomplete(effective.parts)
    }

    private suspend fun resumeLocked(): ErasureOutcome? {
        val scope = pending.read()
        return when {
            scope == null -> null
            targets.tripArmed() -> ErasureOutcome.Blocked
            else -> execute(scope)
        }
    }

    private suspend fun execute(scope: ErasureScope): ErasureOutcome {
        val failed = scope.parts.filterNot { confirmed(it) }
        if (failed.isNotEmpty()) return ErasureOutcome.Incomplete(failed)
        pending.clear()
        return ErasureOutcome.Done
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun confirmed(part: ErasurePart): Boolean = try {
        targets.erase(part)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        onPartFailed(part, e)
        false
    }
}
