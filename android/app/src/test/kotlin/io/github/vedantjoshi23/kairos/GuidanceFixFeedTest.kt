package io.github.vedantjoshi23.kairos

import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.location.api.LocationFixDto
import io.github.vedantjoshi23.kairos.feature.location.api.SamplingHint
import io.github.vedantjoshi23.kairos.feature.location.api.SamplingHints
import io.github.vedantjoshi23.kairos.feature.routing.api.GuidanceApi
import io.github.vedantjoshi23.kairos.feature.routing.api.GuidancePhase
import io.github.vedantjoshi23.kairos.feature.routing.api.GuidanceState
import io.github.vedantjoshi23.kairos.feature.routing.api.GuidanceStop
import io.github.vedantjoshi23.kairos.feature.routing.api.RouteMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * DIV-020: fixes reach guidance from the trip service's stream (screen on or off), once each,
 * only while a trip runs and guidance is on, and the GUIDANCE cadence hint follows exactly that.
 */
class GuidanceFixFeedTest {
    private class FakeGuidance : GuidanceApi {
        val state = MutableStateFlow(GuidanceState())
        val fixes = mutableListOf<LatLng>()
        override val guidance = state

        override fun onFix(position: LatLng, accuracyM: Double) {
            fixes += position
        }

        override fun startGuidance(origin: LatLng, stops: List<GuidanceStop>, mode: RouteMode) = Unit

        override fun updateStops(stops: List<GuidanceStop>) = Unit

        override fun changeMode(mode: RouteMode) = Unit

        override fun nextStop() = Unit

        override fun stopGuidance() = Unit

        override fun setVoice(on: Boolean) = Unit

        override fun setAlarmRinging(ringing: Boolean) = Unit
    }

    private class Hints : SamplingHints {
        val set = mutableListOf<SamplingHint>()

        override fun set(hint: SamplingHint) {
            set += hint
        }
    }

    private fun fix(ms: Long) = LocationFixDto(LatLng(19.0 + ms / 1e6, 72.87), 8.0, ms, fromNetwork = false)

    private val guidance = FakeGuidance()
    private val feed = GuidanceFixFeed(guidance)
    private val tripFixes = MutableSharedFlow<LocationFixDto>(extraBufferCapacity = 16, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private val tripActive = MutableStateFlow(false)
    private val hints = Hints()

    private fun wired(): CoroutineScope =
        CoroutineScope(SupervisorJob() + Dispatchers.Unconfined).also { wireGuidanceFixes(feed, it, tripFixes, guidingSignal(guidance, tripActive), hints) }

    @Test fun aFixBothStreamsCarryReachesGuidanceOnce() {
        feed.offer(fix(1_000))
        feed.offer(fix(1_000))
        feed.offer(fix(900))
        feed.offer(fix(2_000))
        assertEquals(listOf(fix(1_000).position, fix(2_000).position), guidance.fixes)
    }

    @Test fun tripFixesReachGuidanceWhileTheTripRunsAndGuidanceIsOn() {
        val scope = wired()
        tripFixes.tryEmit(fix(1_000))
        assertTrue(guidance.fixes.isEmpty(), "no trip, no guidance: nothing relayed")
        tripActive.value = true
        guidance.state.value = GuidanceState(phase = GuidancePhase.GUIDING)
        tripFixes.tryEmit(fix(2_000))
        tripFixes.tryEmit(fix(2_000))
        tripFixes.tryEmit(fix(3_000))
        assertEquals(listOf(fix(2_000).position, fix(3_000).position), guidance.fixes)
        tripActive.value = false
        tripFixes.tryEmit(fix(4_000))
        assertEquals(2, guidance.fixes.size, "the trip ended: relay stopped")
        scope.cancel()
    }

    @Test fun theCadenceHintIsGuidanceOnlyWhileTripAndGuidanceRunAndRevertsOtherwise() {
        val scope = wired()
        assertEquals(listOf(SamplingHint.NORMAL), hints.set)
        tripActive.value = true
        assertEquals(1, hints.set.size, "a trip alone is NORMAL")
        guidance.state.value = GuidanceState(phase = GuidancePhase.STARTING)
        assertEquals(SamplingHint.GUIDANCE, hints.set.last())
        guidance.state.value = GuidanceState(phase = GuidancePhase.OFF)
        assertEquals(SamplingHint.NORMAL, hints.set.last(), "guidance stopped")
        guidance.state.value = GuidanceState(phase = GuidancePhase.GUIDING)
        assertEquals(SamplingHint.GUIDANCE, hints.set.last())
        tripActive.value = false
        assertEquals(SamplingHint.NORMAL, hints.set.last(), "the trip ended")
        scope.cancel()
    }
}
