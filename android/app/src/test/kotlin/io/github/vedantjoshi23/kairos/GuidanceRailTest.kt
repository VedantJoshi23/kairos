package io.github.vedantjoshi23.kairos

import io.github.vedantjoshi23.kairos.core.config.GatewayResponse
import io.github.vedantjoshi23.kairos.core.config.GatewayTransport
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.routing.api.GuidanceApi
import io.github.vedantjoshi23.kairos.feature.routing.api.GuidancePhase
import io.github.vedantjoshi23.kairos.feature.routing.api.GuidanceState
import io.github.vedantjoshi23.kairos.feature.routing.api.GuidanceStop
import io.github.vedantjoshi23.kairos.feature.routing.api.RouteMode
import io.github.vedantjoshi23.kairos.feature.routing.domain.GatewayRouting
import io.github.vedantjoshi23.kairos.feature.routing.domain.GuidanceAnswer
import io.github.vedantjoshi23.kairos.feature.routing.domain.GuidanceController
import io.github.vedantjoshi23.kairos.feature.routing.domain.GuidancePort
import io.github.vedantjoshi23.kairos.feature.routing.domain.GuidanceText
import io.github.vedantjoshi23.kairos.feature.routing.domain.GuidanceVoice
import io.github.vedantjoshi23.kairos.feature.routing.platform.GatewayGuidancePort
import io.github.vedantjoshi23.kairos.feature.routing.platform.GatewayRoutePort
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * M4 (slice plan; ADR-0014; FEAT-TURN-BY-TURN v0.2.0): no guidance on Rail, and no network call
 * for Rail at all, not for guidance, not for a route preview, not for a line or an order.
 * Also the guidance gate: nothing is sent before the v1.1.0 disclosure (Law 5).
 */
class GuidanceRailTest {
    private var posts = 0
    private val transport = GatewayTransport { _, _ ->
        posts++
        GatewayResponse.Unreachable(timedOut = false)
    }
    private val here = LatLng(19.0, 72.87)
    private val stops = listOf(GuidanceStop(LatLng(19.01, 72.87), "Shop"), GuidanceStop(LatLng(19.02, 72.87), "Station"))
    private val voice = object : GuidanceVoice {
        override val available = true

        override fun speak(text: String) = Unit

        override fun stop() = Unit
    }

    private fun controller(allowed: () -> Boolean = { true }) =
        GuidanceController(GatedGuidancePort(GatewayGuidancePort(transport), allowed), voice, CoroutineScope(SupervisorJob() + Dispatchers.Unconfined), { 0L })

    @Test fun railGuidanceSendsNothing() {
        val c = controller()
        c.startGuidance(here, stops, RouteMode.RAIL)
        c.onFix(here, 5.0)
        c.updateStops(stops.drop(1))
        c.changeMode(RouteMode.RAIL)
        assertEquals(0, posts)
    }

    @Test fun railStartShowsTheRailLine() {
        val c = controller()
        c.startGuidance(here, stops, RouteMode.RAIL)
        assertEquals(GuidanceText.RAIL, c.guidance.value.notice)
        assertEquals(GuidancePhase.FAILED, c.guidance.value.phase)
        assertEquals(0, posts)
    }

    @Test fun railRoutesPreviewsAndOrdersSendNothing() = runBlocking<Unit> {
        val port = GatewayRoutePort(transport)
        val routing = GatewayRouting(port, multiPort = port)
        routing.preview(here, stops[0].position, RouteMode.RAIL)
        routing.multiRoute(here, stops.map { it.position }, RouteMode.RAIL)
        routing.suggestOrder(here, stops.map { it.position }, RouteMode.RAIL)
        assertEquals(0, posts)
    }

    @Test fun theSameCallsOnFootDoAskTheGateway() {
        controller().startGuidance(here, stops, RouteMode.WALK)
        assertEquals(1, posts)
    }

    @Test fun nothingIsSentBeforeTheDisclosureIsInForce() = runBlocking<Unit> {
        var asked = 0
        val gated = GatedGuidancePort({ _, _, _ ->
            asked++
            GuidanceAnswer.Offline
        }, { false })
        assertEquals(GuidanceAnswer.Failed, gated.guide(here, listOf(stops[0].position), "foot"))
        assertEquals(0, asked)
        controller(allowed = { false }).startGuidance(here, stops, RouteMode.WALK)
        assertEquals(0, posts)
    }

    private class RecordingGuidance : GuidanceApi {
        val calls = mutableListOf<String>()
        override val guidance: StateFlow<GuidanceState> = MutableStateFlow(GuidanceState())

        override fun startGuidance(origin: LatLng, stops: List<GuidanceStop>, mode: RouteMode) = Unit

        override fun onFix(position: LatLng, accuracyM: Double) = Unit

        override fun updateStops(stops: List<GuidanceStop>) = Unit

        override fun changeMode(mode: RouteMode) = Unit

        override fun nextStop() = Unit

        override fun stopGuidance() {
            calls += "stop"
        }

        override fun setVoice(on: Boolean) = Unit

        override fun setAlarmRinging(ringing: Boolean) {
            calls += "ringing=$ringing"
        }
    }

    @Test fun anAlarmRingingMutesTheVoiceAndTheTripEndingStopsGuidance() {
        val api = RecordingGuidance()
        val ringing = MutableStateFlow(false)
        val active = MutableStateFlow(true)
        wireGuidance(api, CoroutineScope(SupervisorJob() + Dispatchers.Unconfined), ringing, active)
        assertEquals(listOf("ringing=false"), api.calls)
        ringing.value = true
        assertEquals(listOf("ringing=false", "ringing=true"), api.calls)
        ringing.value = false
        active.value = false
        assertEquals(listOf("ringing=false", "ringing=true", "ringing=false", "stop"), api.calls)
        assertTrue(api.calls.last() == "stop")
    }
}
