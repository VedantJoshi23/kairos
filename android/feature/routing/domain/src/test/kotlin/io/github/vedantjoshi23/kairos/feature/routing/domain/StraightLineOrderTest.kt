package io.github.vedantjoshi23.kairos.feature.routing.domain

import io.github.vedantjoshi23.kairos.core.kernel.Geo
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.routing.api.RouteMode
import io.github.vedantjoshi23.kairos.feature.routing.api.RouteSource
import io.github.vedantjoshi23.kairos.feature.routing.api.StraightLineCause
import kotlinx.coroutines.runBlocking
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The offline order of visit (ADR-0012 point 3; DOM-ROUTING Invariant 2; slice E5): straight-line
 * nearest neighbour from the origin, or from the first stop with no fix; deterministic, with
 * ties to the stop listed first; 1–10 stops; the same answer on every mode, Rail included.
 */
class StraightLineOrderTest {
    private val lon = 72.87

    /** A point [km] north of the equator along one meridian, so distances are easy to reason about. */
    private fun km(km: Double) = LatLng(km / 111.195, lon)

    @Test fun noStopsGiveNoOrder() {
        assertEquals(emptyList(), StraightLineOrder.order(km(0.0), emptyList()))
        assertEquals(emptyList(), StraightLineOrder.order(null, emptyList()))
    }

    @Test fun oneStopIsTheWholeOrder() {
        assertEquals(listOf(0), StraightLineOrder.order(km(5.0), listOf(km(1.0))))
        assertEquals(listOf(0), StraightLineOrder.order(null, listOf(km(1.0))))
        assertEquals(listOf(0), StraightLineOrder.order(null, listOf(km(1.0)), fixedLast = 0))
    }

    @Test fun withNoFixTheFirstStopStartsTheOrder() {
        // A at 0 km, B at 3 km, C at 1 km: from A, C is nearer than B.
        val stops = listOf(km(0.0), km(3.0), km(1.0))
        assertEquals(listOf(0, 2, 1), StraightLineOrder.order(null, stops))
        // The first stop starts even when it is the farthest from the rest.
        // 10 km, then 4 km (6 away) before 3 km (7 away).
        assertEquals(listOf(0, 2, 1), StraightLineOrder.order(null, listOf(km(10.0), km(3.0), km(4.0))))
    }

    @Test fun aFixStartsFromTheNearestStop() {
        // The owner's worked example (KC-188) on a line: You at 2.9 km; A at 0, B at 3, C at 1.
        val stops = listOf(km(0.0), km(3.0), km(1.0))
        assertEquals(listOf(1, 2, 0), StraightLineOrder.order(km(2.9), stops))
        assertEquals(listOf(0, 2, 1), StraightLineOrder.order(km(-1.0), stops))
    }

    @Test fun tiesGoToTheStopListedFirst() {
        // Two stops exactly 1 km either side of the fix.
        assertEquals(listOf(0, 1), StraightLineOrder.order(km(0.0), listOf(km(1.0), km(-1.0))))
        assertEquals(listOf(0, 1), StraightLineOrder.order(km(0.0), listOf(km(-1.0), km(1.0))))
        // Two stops at the same place keep their listed order.
        assertEquals(listOf(1, 2, 0), StraightLineOrder.order(km(0.0), listOf(km(5.0), km(2.0), km(2.0))))
    }

    @Test fun theSameInputAlwaysGivesTheSameOrder() {
        val rnd = Random(7)
        repeat(50) {
            val stops = List(10) { LatLng(19.0 + rnd.nextDouble() * 0.2, 72.8 + rnd.nextDouble() * 0.2) }
            val origin = LatLng(19.1, 72.9)
            val first = StraightLineOrder.order(origin, stops)
            repeat(3) { assertEquals(first, StraightLineOrder.order(origin, stops)) }
        }
    }

    @Test fun everyStepTakesTheNearestRemainingStopForOneToTenStops() {
        val rnd = Random(42)
        for (n in 1..10) {
            repeat(30) {
                val stops = List(n) { LatLng(19.0 + rnd.nextDouble() * 0.3, 72.7 + rnd.nextDouble() * 0.3) }
                val origin = if (rnd.nextBoolean()) LatLng(19.15, 72.85) else null
                val order = StraightLineOrder.order(origin, stops)
                assertEquals(stops.indices.toList(), order.sorted(), "a permutation of $n stops")
                if (origin == null) assertEquals(0, order.first(), "no fix: the first stop starts")
                var at = origin ?: stops[order.first()]
                val left = order.drop(if (origin == null) 1 else 0).toMutableList()
                for (next in left.toList()) {
                    val d = Geo.distanceMeters(at, stops[next])
                    left.forEach { other -> assertTrue(d <= Geo.distanceMeters(at, stops[other]), "nearest first") }
                    left.remove(next)
                    at = stops[next]
                }
            }
        }
    }

    @Test fun aFixedLastStopStaysLast() {
        val stops = listOf(km(0.0), km(3.0), km(1.0), km(2.0))
        assertEquals(listOf(0, 2, 3, 1), StraightLineOrder.order(km(-1.0), stops, fixedLast = 1))
        assertEquals(listOf(2, 3, 1, 0), StraightLineOrder.order(km(1.1), stops, fixedLast = 0))
        // With no fix and the first stop fixed last, the next stop starts.
        assertEquals(listOf(1, 3, 2, 0), StraightLineOrder.order(null, stops, fixedLast = 0))
        // An index that is not a stop is ignored.
        assertEquals(StraightLineOrder.order(km(-1.0), stops), StraightLineOrder.order(km(-1.0), stops, fixedLast = 9))
        assertEquals(StraightLineOrder.order(km(-1.0), stops), StraightLineOrder.order(km(-1.0), stops, fixedLast = -1))
    }

    @Test fun everyModeGetsTheStraightLineOrderOffline() = runBlocking {
        val routing = OfflineRouting()
        val stops = listOf(km(0.0), km(3.0), km(1.0))
        for (mode in RouteMode.entries) {
            val s = routing.suggestOrder(km(2.9), stops, mode)
            assertEquals(listOf(1, 2, 0), s.order, "$mode")
            assertEquals(RouteSource.STRAIGHT_LINE, s.source)
            val cause = if (mode == RouteMode.RAIL) StraightLineCause.RAIL else StraightLineCause.OFFLINE
            assertEquals(cause, s.cause, "$mode")
            assertEquals(cause.label, s.label, "$mode")
        }
        assertEquals(listOf(0, 2, 3, 1), routing.suggestOrder(km(-1.0), stops + km(2.0), RouteMode.WALK, fixedLast = 1).order)
    }

    @Test fun theOrderLabelFollowsItsCause() {
        // DIV-010 owner-proxy ruling (2026-12-11): one label per cause, the same text for TalkBack.
        val table = listOf(
            StraightLineCause.RAIL to "Straight-line order",
            StraightLineCause.OFFLINE to "Straight-line order (offline)",
            StraightLineCause.ROAD_UNAVAILABLE to "Straight-line order (road route unavailable)",
        )
        assertEquals(StraightLineCause.entries.toSet(), table.map { it.first }.toSet(), "every cause has a row")
        val stops = listOf(km(0.0), km(3.0), km(1.0))
        for ((cause, label) in table) {
            val s = StraightLineOrder.suggestion(km(2.9), stops, cause)
            assertEquals(label, s.label, "$cause")
            assertEquals(cause, s.cause)
            assertEquals(RouteSource.STRAIGHT_LINE, s.source)
            // The cause changes only the words, never the order.
            assertEquals(listOf(1, 2, 0), s.order, "$cause")
        }
        // With no gateway: Rail is RAIL; Walk, Cycle and Road are OFFLINE. ROAD_UNAVAILABLE comes from R1's fallback.
        assertEquals(
            listOf(StraightLineCause.OFFLINE, StraightLineCause.OFFLINE, StraightLineCause.OFFLINE, StraightLineCause.RAIL),
            listOf(RouteMode.WALK, RouteMode.CYCLE, RouteMode.DRIVE, RouteMode.RAIL).map { StraightLineOrder.causeWithoutGateway(it) },
        )
    }

    @Test fun theLineRunsFromTheFixThroughTheStopsInOrderWithNoEta() = runBlocking {
        val routing = OfflineRouting()
        val stops = listOf(km(1.0), km(3.0), km(2.0))
        val line = routing.multiRoute(km(0.0), stops, RouteMode.WALK)
        assertEquals(listOf(km(0.0)) + stops, line.points)
        assertEquals(3, line.legs.size)
        line.legs.forEach { assertNull(it.durationS) }
        assertEquals(1_000.0, line.legs[0].distanceM, 1.0)
        assertEquals(2_000.0, line.legs[1].distanceM, 1.0)
        assertEquals(1_000.0, line.legs[2].distanceM, 1.0)
        assertEquals(4_000.0, line.totalM, 3.0)
        assertEquals("Straight line (offline)", line.label)
        assertEquals(RouteSource.STRAIGHT_LINE, line.source)
    }

    @Test fun withNoFixTheLineStartsAtTheFirstStop() = runBlocking {
        val line = OfflineRouting().multiRoute(null, listOf(km(1.0), km(3.0)), RouteMode.CYCLE)
        assertEquals(listOf(km(1.0), km(3.0)), line.points)
        assertEquals(1, line.legs.size)
        assertEquals(0, OfflineRouting().multiRoute(null, listOf(km(1.0)), RouteMode.CYCLE).legs.size)
        assertEquals(0.0, OfflineRouting().multiRoute(null, emptyList(), RouteMode.CYCLE).totalM)
    }

    @Test fun railDrawsTheSameStraightLineWithItsOwnLabel() = runBlocking {
        val routing = OfflineRouting()
        val stops = listOf(km(1.0), km(3.0))
        val rail = routing.multiRoute(km(0.0), stops, RouteMode.RAIL)
        assertEquals(routing.multiRoute(km(0.0), stops, RouteMode.DRIVE).points, rail.points)
        assertEquals("Rail: straight line (no rail routing)", rail.label)
    }
}
