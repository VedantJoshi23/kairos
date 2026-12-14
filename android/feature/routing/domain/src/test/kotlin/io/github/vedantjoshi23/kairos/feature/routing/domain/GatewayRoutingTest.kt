package io.github.vedantjoshi23.kairos.feature.routing.domain

import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.routing.api.PreviewUnavailable
import io.github.vedantjoshi23.kairos.feature.routing.api.RouteMode
import io.github.vedantjoshi23.kairos.feature.routing.api.RoutePreview
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class GatewayRoutingTest {
    private val from = LatLng(28.6139, 77.2090)
    private val to = LatLng(28.6328, 77.2195)
    private val ok = RouteAnswer.Ok(listOf(from, to), 2_400.0, 600.0, "Route by OSRM", "https://www.openstreetmap.org/fixthemap")

    private class RecordingPort(val answer: RouteAnswer) : RoutePort {
        val profiles = mutableListOf<String>()

        override suspend fun route(from: LatLng, to: LatLng, profile: String): RouteAnswer {
            profiles += profile
            return answer
        }
    }

    @Test fun eachModeAsksItsProfile() = runBlocking<Unit> {
        val port = RecordingPort(ok)
        val routing = GatewayRouting(port)
        for (mode in listOf(RouteMode.WALK, RouteMode.CYCLE, RouteMode.DRIVE)) {
            val road = assertIs<RoutePreview.Road>(routing.preview(from, to, mode))
            assertEquals(2_400.0, road.distanceM)
            assertEquals(mode, road.mode)
            assertEquals(GatewayRouting.roadLabel(mode), road.label)
        }
        assertEquals(listOf("foot", "bike", "car"), port.profiles)
        assertEquals("By road (car estimate)", GatewayRouting.roadLabel(RouteMode.DRIVE))
    }

    @Test fun railSendsNoRequestAndDrawsAStraightLine() = runBlocking<Unit> {
        // FEAT-ROUTE-PREVIEW v1.2.0 §3 (ADR-0014): no request on Rail.
        val port = RecordingPort(ok)
        val straight = assertIs<RoutePreview.Straight>(GatewayRouting(port).preview(from, to, RouteMode.RAIL))
        assertTrue(port.profiles.isEmpty())
        assertEquals(OfflineRouting.RAIL_LINE_LABEL, straight.label)
        assertEquals(listOf(from, to), straight.points)
    }

    @Test fun failuresAreUnavailableByCause() = runBlocking<Unit> {
        val cases = mapOf(
            RouteAnswer.Offline to PreviewUnavailable.OFFLINE,
            RouteAnswer.Busy to PreviewUnavailable.BUSY,
            RouteAnswer.Failed to PreviewUnavailable.BUSY,
            RouteAnswer.NoRoute to PreviewUnavailable.NO_ROUTE,
        )
        cases.forEach { (answer, reason) ->
            val preview = GatewayRouting(RecordingPort(answer)).preview(from, to, RouteMode.WALK)
            assertEquals(RoutePreview.Unavailable(reason), preview)
            assertEquals(reason.label, preview.label)
        }
    }

    @Test fun withNoMultiStopPortOrderAndLineStayOnTheDevice() = runBlocking<Unit> {
        val port = RecordingPort(ok)
        val routing = GatewayRouting(port)
        routing.suggestOrder(from, listOf(to, from), RouteMode.WALK)
        routing.multiRoute(from, listOf(to), RouteMode.WALK)
        assertTrue(port.profiles.isEmpty())
    }

    @Test fun offlineRoutingHasNoRoadPreview() = runBlocking<Unit> {
        assertEquals(RoutePreview.Unavailable(PreviewUnavailable.OFFLINE), OfflineRouting().preview(from, to, RouteMode.DRIVE))
        assertIs<RoutePreview.Straight>(OfflineRouting().preview(from, to, RouteMode.RAIL))
    }
}
