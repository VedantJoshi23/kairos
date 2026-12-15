package io.github.vedantjoshi23.kairos.erasure

import kotlinx.coroutines.flow.Flow
import java.util.concurrent.atomic.AtomicBoolean

/**
 * When a pending erasure is retried (Law 6; FEAT-LOCAL-ERASURE v1.1.0 section 3), apart from the
 * Android wiring so it runs on the JVM. [LocalErasure.resume] itself refuses while a trip is
 * armed (Law 1), so a retry never touches a running trip.
 */
object ErasureResume {
    /**
     * Runs [resume] at once if the phone is unlocked (credential-encrypted storage is readable).
     * Otherwise waits: [register] is given a callback for the unlock, and [resume] runs once
     * when it fires, however many times it is called.
     */
    fun whenUnlocked(isUnlocked: () -> Boolean, register: (onUnlocked: () -> Unit) -> Unit, resume: () -> Unit) {
        if (isUnlocked()) {
            resume()
            return
        }
        val fired = AtomicBoolean(false)
        register { if (fired.compareAndSet(false, true)) resume() }
    }

    /**
     * Calls [resume] each time a trip ends (active turns from true to false), so a request that
     * was blocked at start does not wait for the next cold start. Never at start-up and never
     * while a trip runs.
     */
    suspend fun whenTripEnds(active: Flow<Boolean>, resume: suspend () -> Unit) {
        var was = false
        active.collect { now ->
            if (was && !now) resume()
            was = now
        }
    }
}
