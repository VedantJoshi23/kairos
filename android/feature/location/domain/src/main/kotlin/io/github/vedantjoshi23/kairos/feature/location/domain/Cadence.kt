package io.github.vedantjoshi23.kairos.feature.location.domain

import io.github.vedantjoshi23.kairos.feature.location.api.SamplingHint

/** How often a fix source is asked for fixes: the wanted [intervalMs], and the fastest it may deliver, [minIntervalMs]. */
data class SamplingRequest(val intervalMs: Long, val minIntervalMs: Long)

/**
 * Sampling cadence (DOM-LOCATION v1.1.0 §4). The in-use UI samples at 5 s and the trip service at
 * 15 s (never faster than 5 s). The GUIDANCE hint asks about 1 s, only inside trip scope, and is
 * always denser than the trip's normal sampling. Because 1 s divides both normal intervals,
 * every fix the normal cadence would deliver is also delivered with GUIDANCE on: BC1 always
 * gets a superset (Law 1).
 */
object Cadence {
    const val IN_USE_MS = 5_000L
    const val TRIP_MS = 15_000L
    const val TRIP_MIN_MS = 5_000L
    const val GUIDANCE_MS = 1_000L

    fun request(tripScope: Boolean, hint: SamplingHint): SamplingRequest = when {
        !tripScope -> SamplingRequest(IN_USE_MS, TRIP_MIN_MS)
        hint == SamplingHint.GUIDANCE -> SamplingRequest(GUIDANCE_MS, GUIDANCE_MS)
        else -> SamplingRequest(TRIP_MS, TRIP_MIN_MS)
    }
}

/**
 * Applies the right [SamplingRequest] to a live fix request: once on start, then at once on every
 * change of hint, so the cadence is back to normal the moment guidance stops (well inside 1 s).
 * It never closes the request, so no fix is lost across a change. Outside trip scope the hint is ignored.
 */
class CadenceController(private val tripScope: Boolean, private val apply: (SamplingRequest) -> Unit) {
    private var current: SamplingRequest? = null

    fun start() = set(SamplingHint.NORMAL)

    fun set(hint: SamplingHint) {
        val next = Cadence.request(tripScope, hint)
        if (next != current) {
            current = next
            apply(next)
        }
    }
}
