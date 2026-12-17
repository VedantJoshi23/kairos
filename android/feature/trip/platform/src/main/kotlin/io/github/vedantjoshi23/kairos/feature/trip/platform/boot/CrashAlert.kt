package io.github.vedantjoshi23.kairos.feature.trip.platform.boot

import android.content.Context
import android.os.SystemClock
import androidx.annotation.VisibleForTesting
import io.github.vedantjoshi23.kairos.feature.trip.data.bootrecord.BootRecordStore
import io.github.vedantjoshi23.kairos.feature.trip.domain.ResumeOffer
import io.github.vedantjoshi23.kairos.feature.trip.domain.TripBootRecord
import io.github.vedantjoshi23.kairos.feature.trip.platform.ResumableTrip
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.InterruptedNotifier
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean

/**
 * An uncaught exception ends the process, and the trip service lives in it (ADR-0015 is the
 * isolation; until then this is the interim). Bug 14: a crash during a running trip must not cost
 * the trip silently. From the crashing thread, before the process dies, this raises R25 "Trip alarm
 * interrupted" at once and keeps the watchdog scheduled, so the alert does not wait for the
 * heartbeat to go stale (90 s, or 9 to 14 minutes in older builds). Reads only the device-protected
 * record; every step is bounded and none may throw into the crash path (Law 1, STD-CODE rule 5).
 *
 * It runs once per process (DIV-031 C1): two threads crashing together would otherwise post the insistent alert
 * twice. The time bound is: at most 1 s to read the record, plus up to 1.7 s for `Notifications.clearOthers` inside
 * `raise`; about 3 s in all, under the 5 s input timeout. The wait is what makes the alert audible on API 36 (DIV-023).
 */
object CrashAlert {
    private const val READ_TIMEOUT_MS = 1_000L

    private val ran = AtomicBoolean(false)

    @VisibleForTesting
    fun resetForTest() = ran.set(false)

    /** Returns true when R25 was raised. [serviceRunning] is whether this process runs the trip service. */
    fun onProcessCrash(
        context: Context,
        serviceRunning: Boolean = ServiceLiveness.running,
        readRecord: suspend () -> TripBootRecord? = { BootRecordStore.read(context) },
        raise: (TripBootRecord) -> Unit = { InterruptedNotifier.raise(context, it.destinationLabel, it.armedStopLabels, it.armedStopCount) },
    ): Boolean {
        if (!ran.compareAndSet(false, true)) return false
        if (!serviceRunning) return false
        val record = runCatching { runBlocking { withTimeoutOrNull(READ_TIMEOUT_MS) { readRecord() } } }.getOrNull()
        val raised = record != null &&
            ResumeOffer.shouldOffer(record, serviceRunning = false, resumable = true) &&
            runCatching { raise(record) }.isSuccess
        // Whatever happened above, the watchdog stays the backstop: it repeats the alert until the trip resumes or ends.
        runCatching { Watchdog.schedule(context, if (raised) SafetyTiming.WATCHDOG_PERIOD_MS else SafetyTiming.WATCHDOG_ARMED_DELAY_MS) }
        return raised
    }
}

/** For the app's launch: the armed trip record, if any (device-protected storage; never throws). */
object InterruptedTrip {
    /** The armed record, only when a resume would restore a trip ([ResumableTrip]; DIV-031 C3). */
    suspend fun pending(context: Context): TripBootRecord? = runCatching {
        val record = BootRecordStore.read(context)?.takeIf { it.armed } ?: return@runCatching null
        val resumable = ResumableTrip.load(context, System.currentTimeMillis(), SystemClock.elapsedRealtime()) != null
        record.takeIf { ResumeOffer.shouldOffer(it, serviceRunning = false, resumable = resumable) }
    }.getOrNull()
}
