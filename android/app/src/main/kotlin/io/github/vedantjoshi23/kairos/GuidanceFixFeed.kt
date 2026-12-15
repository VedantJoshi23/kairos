package io.github.vedantjoshi23.kairos

import io.github.vedantjoshi23.kairos.feature.location.api.LocationFixDto
import io.github.vedantjoshi23.kairos.feature.location.api.SamplingHint
import io.github.vedantjoshi23.kairos.feature.location.api.SamplingHints
import io.github.vedantjoshi23.kairos.feature.routing.api.GuidanceApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/*
 * How fixes reach guidance (DIV-020; FEAT-TURN-BY-TURN §2; DOM-LOCATION v1.1.0 §4). The trip
 * foreground service already collects the trip-scope fix stream; it copies each fix out after the
 * trip engine has handled it (TripService.fixes), and this relay hands them to guidance in a
 * process-scope coroutine, so guidance keeps going with the screen off. The map's in-use fixes
 * may feed it too while the app is in front; a fix both streams carry is delivered once. All of
 * it is one-way: nothing flows from guidance back to the trip or the alarm path (Laws 1, 2), no
 * location stream is opened for it and no background permission is asked (Law 3).
 */

/** The one door fixes enter guidance through. A fix not newer than the last one handed over (a duplicate from the other stream) is dropped. */
class GuidanceFixFeed(private val guidance: GuidanceApi) {
    private var lastElapsedMs = Long.MIN_VALUE

    fun offer(fix: LocationFixDto) {
        if (fix.elapsedMs <= lastElapsedMs) return
        lastElapsedMs = fix.elapsedMs
        guidance.onFix(fix.position, fix.accuracyM)
    }
}

/** Guidance and its fix door, built once for the process. */
class GuidanceApp(val api: GuidanceApi, val feed: GuidanceFixFeed)

/**
 * While a trip runs and guidance is on, relays [tripFixes] to [feed] and holds the GUIDANCE
 * cadence hint; in every other case the hint is NORMAL again, at once, and nothing is relayed.
 */
fun wireGuidanceFixes(
    guidance: GuidanceApi,
    feed: GuidanceFixFeed,
    scope: CoroutineScope,
    tripFixes: Flow<LocationFixDto>,
    tripActive: Flow<Boolean>,
    hints: SamplingHints,
) {
    val guiding = combine(tripActive, guidance.guidance.map { it.running }) { trip, running -> trip && running }.distinctUntilChanged()
    scope.launch { guiding.collectLatest { on -> if (on) tripFixes.collect { fix -> runCatching { feed.offer(fix) } } } }
    scope.launch { guiding.collect { on -> hints.set(if (on) SamplingHint.GUIDANCE else SamplingHint.NORMAL) } }
}
