package io.github.vedantjoshi23.kairos.feature.routing.domain

import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.routing.api.RouteLeg
import io.github.vedantjoshi23.kairos.feature.routing.api.RouteMode
import io.github.vedantjoshi23.kairos.feature.routing.api.RouteSource
import io.github.vedantjoshi23.kairos.feature.routing.api.StraightLineCause
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Slice R1 (FEAT-ROUTE-PREVIEW v1.1.0 §3, §7; ADR-0012; DOM-ROUTING Invariants 2 and 5): the
 * road order and line through the gateway, the straight-line fallback by cause, and a client
 * that never asks more than it must.
 */
class MultiRoutingTest {
    private val you = LatLng(18.9220, 72.8258)
    private val a = LatLng(18.9398, 72.8347)
    private val b = LatLng(18.9322, 72.8311)
    private val c = LatLng(18.9300, 72.8200)
    private val roadLine = listOf(you, LatLng(18.925, 72.823), c, a, b)

    private class Call(val origin: LatLng?, val stops: List<LatLng>, val profile: String, val optimise: Boolean, val fixedLast: Boolean)

    /** Answers with [answer] (given the call), recording every request. */
    private class FakePort(var answer: (Call) -> MultiRouteAnswer) : MultiRoutePort {
        val calls = mutableListOf<Call>()

        override suspend fun multi(origin: LatLng?, stops: List<LatLng>, profile: String, optimise: Boolean, fixedLast: Boolean): MultiRouteAnswer {
            val call = Call(origin, stops, profile, optimise, fixedLast)
            calls += call
            return answer(call)
        }
    }

    private fun legs(n: Int) = List(n) { RouteLeg(1_000.0 * (it + 1), 600.0 * (it + 1)) }

    private fun okFor(order: List<Int>?) = { call: Call ->
        MultiRouteAnswer.Ok(order, legs(call.stops.size + (if (call.origin == null) 0 else 1) - 1), roadLine, "Route by OSRM")
    }

    private val noPreview = RoutePort { _, _, _ -> RouteAnswer.Failed }
    private var now = 1_000_000L

    private fun routing(port: FakePort, allowed: Boolean = true) = GatewayRouting(noPreview, port, roadAllowed = { allowed }, nowMs = { now })

    @Test fun onlineTheOrderIsTheRoadOrderAndItsLineNeedsNoSecondRequest() = runBlocking<Unit> {
        val port = FakePort(okFor(listOf(2, 0, 1)))
        val r = routing(port)
        val s = r.suggestOrder(you, listOf(a, b, c), RouteMode.WALK)
        assertEquals(listOf(2, 0, 1), s.order)
        assertEquals(RouteSource.ROAD, s.source)
        assertNull(s.cause)
        assertEquals(GatewayRouting.ROAD_ORDER_LABEL, s.label)
        val call = port.calls.single()
        assertEquals("foot", call.profile)
        assertTrue(call.optimise)
        // Drawing the suggested order (from a fix 40 m on) reuses the line that came with it.
        val line = r.multiRoute(LatLng(18.9223, 72.8259), listOf(c, a, b), RouteMode.WALK)
        assertEquals(1, port.calls.size)
        assertEquals(RouteSource.ROAD, line.source)
        assertEquals(roadLine, line.line)
        assertEquals(listOf(you, c, a, b), line.points)
        assertEquals(3, line.legs.size)
        assertEquals(600.0 + 1_200.0 + 1_800.0, line.totalS)
        assertEquals("Route by OSRM", line.attribution)
        assertEquals(GatewayRouting.roadLabel(RouteMode.WALK), line.label)
    }

    /** DIV-028: a suggestion that is no shorter than the order already drawn never replaces it. */
    @Test fun aRoadOrderLongerThanTheDrawnOneIsNotSuggested() = runBlocking<Unit> {
        // The current order a, b, c is drawn first: legs of 1, 2 and 3 km (the fake's 6 km). The "optimised" order is
        // answered with longer legs, so the user's order stays.
        val port = FakePort { call ->
            val n = call.stops.size + (if (call.origin == null) 0 else 1) - 1
            val scale = if (call.optimise) 2.0 else 1.0
            MultiRouteAnswer.Ok(if (call.optimise) listOf(2, 0, 1) else null, List(n) { RouteLeg(scale * 1_000.0 * (it + 1), 600.0) }, roadLine, "Route by OSRM")
        }
        val r = routing(port)
        r.multiRoute(you, listOf(a, b, c), RouteMode.WALK)
        val s = r.suggestOrder(you, listOf(a, b, c), RouteMode.WALK)
        assertEquals(listOf(0, 1, 2), s.order)
        assertEquals(GatewayRouting.KEPT_ORDER_LABEL, s.label)
        assertEquals("No shorter order found by road", s.label, "DIV-028 R2 wording")
        assertEquals("no shorter order found", StraightLineOrder.KEPT_SUFFIX)
        assertNull(s.cause)
    }

    @Test fun aShorterRoadOrderIsStillSuggested() = runBlocking<Unit> {
        val port = FakePort { call ->
            val n = call.stops.size + (if (call.origin == null) 0 else 1) - 1
            val scale = if (call.optimise) 0.5 else 1.0
            MultiRouteAnswer.Ok(if (call.optimise) listOf(2, 0, 1) else null, List(n) { RouteLeg(scale * 1_000.0 * (it + 1), 600.0) }, roadLine, "Route by OSRM")
        }
        val r = routing(port)
        r.multiRoute(you, listOf(a, b, c), RouteMode.WALK)
        assertEquals(listOf(2, 0, 1), r.suggestOrder(you, listOf(a, b, c), RouteMode.WALK).order)
    }

    @Test fun theStraightLineOrderNeverLengthensThePath() {
        // Stops on a line at 1, 2 and 3 km from the origin, already in the best order: it stays.
        val km = { x: Double -> LatLng(0.0, x / 111.195) }
        val stops = listOf(km(1.0), km(2.0), km(3.0))
        val s = StraightLineOrder.suggestion(km(0.0), stops, StraightLineCause.OFFLINE)
        assertEquals(listOf(0, 1, 2), s.order)
        // Whatever the order, the result is never longer than the order passed in.
        val worse = listOf(km(2.0), km(1.0), km(3.0))
        val kept = StraightLineOrder.suggestion(km(1.4), worse, StraightLineCause.OFFLINE)
        assertTrue(StraightLineOrder.pathLengthM(km(1.4), kept.order.map { worse[it] }) <= StraightLineOrder.pathLengthM(km(1.4), worse))
    }

    @Test fun aFixedLastStopIsSentLastAndMappedBack() = runBlocking<Unit> {
        // The caller fixes stop 0 last; the port sees [b, c, a] and answers "c, b, then a".
        val port = FakePort(okFor(listOf(1, 0, 2)))
        val s = routing(port).suggestOrder(you, listOf(a, b, c), RouteMode.CYCLE, fixedLast = 0)
        val call = port.calls.single()
        assertEquals(listOf(b, c, a), call.stops)
        assertTrue(call.fixedLast)
        assertEquals("bike", call.profile)
        assertEquals(listOf(2, 1, 0), s.order)
    }

    @Test fun theStraightLineOrderFollowsItsCause() = runBlocking<Unit> {
        val stops = listOf(a, b, c)
        val straight = StraightLineOrder.order(you, stops)
        val cases = mapOf(
            MultiRouteAnswer.Offline to StraightLineCause.OFFLINE,
            MultiRouteAnswer.Busy(30) to StraightLineCause.ROAD_UNAVAILABLE,
            MultiRouteAnswer.Busy(null) to StraightLineCause.ROAD_UNAVAILABLE,
            MultiRouteAnswer.Failed to StraightLineCause.ROAD_UNAVAILABLE,
            // An answer whose order is not a permutation of the stops is not trusted.
            MultiRouteAnswer.Ok(listOf(0, 0, 1), legs(3), roadLine, "") to StraightLineCause.ROAD_UNAVAILABLE,
            MultiRouteAnswer.Ok(null, legs(3), roadLine, "") to StraightLineCause.ROAD_UNAVAILABLE,
        )
        cases.forEach { (answer, cause) ->
            val s = routing(FakePort { answer }).suggestOrder(you, stops, RouteMode.DRIVE)
            assertEquals(straight, s.order)
            assertEquals(RouteSource.STRAIGHT_LINE, s.source)
            assertEquals(cause, s.cause)
            assertEquals(cause.label, s.label)
        }
    }

    @Test fun railAndOneStopNeverAsk() = runBlocking<Unit> {
        val port = FakePort(okFor(listOf(0, 1)))
        val r = routing(port)
        val s = r.suggestOrder(you, listOf(a, b), RouteMode.RAIL)
        assertEquals(StraightLineCause.RAIL, s.cause)
        val line = r.multiRoute(you, listOf(a, b), RouteMode.RAIL)
        assertEquals(OfflineRouting.RAIL_LINE_LABEL, line.label)
        assertEquals(line.points, line.line)
        // One stop and no fix: nothing to draw, nothing to ask.
        r.multiRoute(null, listOf(a), RouteMode.WALK)
        r.suggestOrder(you, listOf(a), RouteMode.WALK)
        assertTrue(port.calls.isEmpty())
    }

    @Test fun beforeTheDisclosureNothingIsSent() = runBlocking<Unit> {
        // FEAT-LOCATION-CONSENT v1.1.0 §3: the new disclosure comes before the first request.
        val port = FakePort(okFor(listOf(0, 1)))
        val r = routing(port, allowed = false)
        assertEquals(StraightLineCause.ROAD_UNAVAILABLE, r.suggestOrder(you, listOf(a, b), RouteMode.WALK).cause)
        assertEquals(GatewayRouting.UNAVAILABLE_LINE_LABEL, r.multiRoute(you, listOf(a, b), RouteMode.WALK).label)
        assertTrue(port.calls.isEmpty())
    }

    @Test fun theLineFallsBackStraightAndLabelledByCause() = runBlocking<Unit> {
        val offline = routing(FakePort { MultiRouteAnswer.Offline }).multiRoute(you, listOf(a, b), RouteMode.WALK)
        assertEquals(OfflineRouting.LINE_LABEL, offline.label)
        assertEquals(RouteSource.STRAIGHT_LINE, offline.source)
        assertNull(offline.totalS)
        assertTrue(offline.legs.all { it.durationS == null })
        val failed = routing(FakePort { MultiRouteAnswer.Failed }).multiRoute(you, listOf(a, b), RouteMode.WALK)
        assertEquals(GatewayRouting.UNAVAILABLE_LINE_LABEL, failed.label)
        // Legs that don't match the stops are not drawn as a road.
        val short = routing(FakePort { MultiRouteAnswer.Ok(null, legs(1), roadLine, "") }).multiRoute(you, listOf(a, b), RouteMode.WALK)
        assertEquals(GatewayRouting.UNAVAILABLE_LINE_LABEL, short.label)
        val noLine = routing(FakePort { MultiRouteAnswer.Ok(null, legs(2), listOf(you), "") }).multiRoute(you, listOf(a, b), RouteMode.WALK)
        assertEquals(RouteSource.STRAIGHT_LINE, noLine.source)
    }

    @Test fun aThrottledClientFallsBackAndWaitsOutRetryAfter() = runBlocking<Unit> {
        // The R1 done-when: throttling makes the client fall back, and it does not ask again early.
        val port = FakePort { MultiRouteAnswer.Busy(retryAfterS = 20) }
        val r = routing(port)
        assertEquals(StraightLineCause.ROAD_UNAVAILABLE, r.suggestOrder(you, listOf(a, b, c), RouteMode.WALK).cause)
        now += 10_000
        assertEquals(GatewayRouting.UNAVAILABLE_LINE_LABEL, r.multiRoute(you, listOf(a, b), RouteMode.WALK).label)
        assertEquals(1, port.calls.size)
        now += 11_000
        port.answer = okFor(null)
        assertEquals(RouteSource.ROAD, r.multiRoute(you, listOf(a, b), RouteMode.WALK).source)
        assertEquals(2, port.calls.size)
    }

    @Test fun theClientKeepsUnderTheGatewayCap() = runBlocking<Unit> {
        val port = FakePort(okFor(null))
        val r = routing(port)
        // Six different stop sets in one minute: the sixth is drawn straight, not sent.
        val sets = List(6) { i -> listOf(a, LatLng(18.95 + i * 0.01, 72.84)) }
        val lines = sets.map { r.multiRoute(you, it, RouteMode.WALK) }
        assertEquals(GatewayRouting.CLIENT_PER_MINUTE, port.calls.size)
        assertEquals(RouteSource.STRAIGHT_LINE, lines.last().source)
        // Asked again, the first five come from memory.
        sets.take(5).forEach { assertEquals(RouteSource.ROAD, r.multiRoute(you, it, RouteMode.WALK).source) }
        assertEquals(GatewayRouting.CLIENT_PER_MINUTE, port.calls.size)
        now += RequestBudget.WINDOW_MS
        assertEquals(RouteSource.ROAD, r.multiRoute(you, sets.last(), RouteMode.WALK).source)
    }

    @Test fun theMemoMatchesModeStopsAndANearbyOriginForTenMinutes() = runBlocking<Unit> {
        val port = FakePort(okFor(null))
        val r = routing(port)
        r.multiRoute(you, listOf(a, b), RouteMode.WALK)
        r.multiRoute(you, listOf(a, b), RouteMode.WALK)
        assertEquals(1, port.calls.size)
        r.multiRoute(you, listOf(b, a), RouteMode.WALK) // a new order
        r.multiRoute(you, listOf(a, b), RouteMode.DRIVE) // a new mode
        r.multiRoute(LatLng(18.9300, 72.8258), listOf(a, b), RouteMode.WALK) // You moved about 900 m
        r.multiRoute(null, listOf(a, b), RouteMode.WALK) // no fix
        assertEquals(5, port.calls.size)
        now += 11 * 60_000L
        r.multiRoute(you, listOf(a, b), RouteMode.WALK)
        assertEquals(6, port.calls.size)
    }

    @Test fun budgetAndMemoBounds() {
        val budget = RequestBudget(2) { now }
        assertTrue(budget.tryTake())
        budget.backOff(null)
        assertTrue(!budget.tryTake())
        now += RequestBudget.DEFAULT_BACK_OFF_S * 1_000
        assertTrue(budget.tryTake())
        assertTrue(!budget.tryTake(), "two in the window")
        val memo = RouteMemo({ now }, maxEntries = 1)
        val route = StraightLinePath.route(you, listOf(a), "x")
        memo.put("foot", you, listOf(a), route)
        memo.put("foot", you, listOf(b), route)
        assertNull(memo.get("foot", you, listOf(a)))
        assertEquals(route, memo.get("foot", you, listOf(b)))
        assertNull(memo.get("foot", null, listOf(b)))
    }
}
