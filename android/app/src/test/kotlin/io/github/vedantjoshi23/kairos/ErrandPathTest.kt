package io.github.vedantjoshi23.kairos

import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.map.platform.Overlay
import io.github.vedantjoshi23.kairos.feature.routing.api.RouteMode
import io.github.vedantjoshi23.kairos.feature.routing.domain.OfflineRouting
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopPrompt
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopState
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService
import io.github.vedantjoshi23.kairos.feature.trip.ui.StopDraft
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The errand order and path through app/ (slice E5; FEAT-ERRAND-TRIP §2 "via app/"; ADR-0012
 * point 3): "Suggest order" reorders the plan and the running trip only when tapped, with its
 * label while the order holds; the path runs from "You" (when a fix is held) through the stops
 * still to visit, in order, as straight legs with no ETA.
 */
class ErrandPathTest {
    private val routing = OfflineRouting()

    /** Stops on one meridian in Mumbai, [km] north of 19° N. */
    private fun at(km: Double) = LatLng(19.0 + km / 111.195, 72.87)

    private fun draft(id: String, km: Double) = at(km).let { StopDraft(id, it.lat, it.lon, name = id) }

    private fun state(vararg stops: StopDraft) = ErrandUiState().apply { plan.addAll(stops) }

    @Test fun suggestOrderReordersThePlanFromTheFixAndLabelsIt() = runBlocking {
        // A at 3 km, B at 1 km, C at 2 km, planned out of order; You at 0 km.
        val s = state(draft("A", 3.0), draft("B", 1.0), draft("C", 2.0))
        assertNull(s.orderLabel(s.plan.map { it.id }))
        suggestPlanOrder(s, routing, at(0.0), RouteMode.WALK)
        assertEquals(listOf("B", "C", "A"), s.plan.map { it.id })
        assertEquals("Straight-line order (offline)", s.orderLabel(s.plan.map { it.id }))
    }

    @Test fun withNoFixTheFirstStopStaysFirst() = runBlocking {
        val s = state(draft("A", 3.0), draft("B", 0.0), draft("C", 2.0))
        suggestPlanOrder(s, routing, null, RouteMode.RAIL)
        assertEquals(listOf("A", "C", "B"), s.plan.map { it.id })
    }

    @Test fun oneStopIsLeftAloneAndAMoveDropsTheLabel() = runBlocking {
        val one = state(draft("A", 3.0))
        suggestPlanOrder(one, routing, at(0.0), RouteMode.WALK)
        assertNull(one.applied)
        val s = state(draft("A", 3.0), draft("B", 1.0), draft("C", 2.0))
        suggestPlanOrder(s, routing, at(0.0), RouteMode.WALK)
        // The user's own order is never overwritten; the label goes once it is no longer the suggestion.
        s.move(0, 2)
        assertEquals(listOf("C", "A", "B"), s.plan.map { it.id })
        assertNull(s.orderLabel(s.plan.map { it.id }))
    }

    @Test fun aSuggestionForAPlanThatChangedMeanwhileIsDropped() {
        val s = state(draft("A", 3.0), draft("B", 1.0))
        s.applyPlanOrder(listOf(2, 1, 0), "Straight-line order (offline)")
        assertEquals(listOf("A", "B"), s.plan.map { it.id })
        assertNull(s.applied)
    }

    @Test fun midTripTheStopsStillToVisitAreOrderedAndDoneStopsKeepTheFront() = runBlocking {
        val t = trip(
            stop("A", 3.0, StopState.PENDING),
            stop("B", 0.5, StopState.DONE),
            stop("C", 1.0, StopState.ARRIVED),
            stop("D", 2.0, StopState.PENDING),
        )
        val (ids, applied) = suggestTripOrder(t, routing, at(0.0))!!
        assertEquals(listOf("B", "C", "D", "A"), ids)
        assertEquals(listOf("C", "D", "A"), applied.ids)
        assertEquals("Straight-line order (offline)", applied.label)
        // One stop left to visit: nothing to suggest.
        assertNull(suggestTripOrder(trip(stop("A", 3.0, StopState.DONE), stop("B", 1.0, StopState.PENDING)), routing, null))
    }

    @Test fun doneStopsKeepTheFrontInTheirOrderAndOnlyPendingAndArrivedStopsMove() = runBlocking {
        // DIV-010 ruling: done stops stay first, in their relative order, so they keep their numbers.
        val t = trip(
            stop("P", 5.0, StopState.DONE, doneAt = 9),
            stop("Q", 4.0, StopState.DONE, doneAt = 2),
            stop("A", 3.0, StopState.PENDING),
            stop("C", 1.0, StopState.ARRIVED),
            stop("D", 2.0, StopState.PENDING),
        )
        for (me in listOf(at(0.0), at(2.4), null)) {
            val ids = suggestTripOrder(t, routing, me)!!.first
            assertEquals(listOf("P", "Q"), ids.take(2), "done stops in place")
            assertEquals(setOf("A", "C", "D"), ids.drop(2).toSet(), "only pending and arrived stops are permuted")
            assertEquals(5, ids.size)
        }
        assertEquals(listOf("P", "Q", "C", "D", "A"), suggestTripOrder(t, routing, at(0.0))!!.first)
    }

    @Test fun aMidTripOrderStartsFromTheFixThenTheLastDoneStopThenTheFirstStopLeft() = runBlocking {
        val open = arrayOf(stop("A", 3.0, StopState.PENDING), stop("C", 1.0, StopState.ARRIVED), stop("D", 2.0, StopState.PENDING))
        // Done at 0.5 km long ago, and at 3.2 km most recently.
        val t = trip(stop("Q", 0.5, StopState.DONE, doneAt = 1), stop("P", 3.2, StopState.DONE, doneAt = 7), *open)
        // 1. The last held trip fix.
        assertEquals(at(0.0), tripOrderOrigin(t, at(0.0)))
        assertEquals(listOf("C", "D", "A"), suggestTripOrder(t, routing, at(0.0))!!.second.ids)
        // 2. No fix: the most recently done stop (P, at 3.2 km), not the one listed first.
        assertEquals(at(3.2), tripOrderOrigin(t, null))
        assertEquals(listOf("A", "D", "C"), suggestTripOrder(t, routing, null)!!.second.ids)
        // 3. Neither: the first remaining stop in the current order (A) starts.
        val fresh = trip(*open)
        assertNull(tripOrderOrigin(fresh, null))
        assertEquals(listOf("A", "D", "C"), suggestTripOrder(fresh, routing, null)!!.first)
        val freshC = trip(open[1], open[0], open[2])
        assertEquals(listOf("C", "D", "A"), suggestTripOrder(freshC, routing, null)!!.first)
    }

    @Test fun railLabelsTheOrderWithoutOffline() = runBlocking {
        val t = trip(stop("A", 3.0, StopState.PENDING), stop("C", 1.0, StopState.PENDING)).copy(mode = TravelMode.RAIL)
        assertEquals("Straight-line order", suggestTripOrder(t, routing, at(0.0))!!.second.label)
        val s = state(draft("A", 3.0), draft("B", 1.0))
        suggestPlanOrder(s, routing, at(0.0), RouteMode.RAIL)
        assertEquals("Straight-line order", s.orderLabel(s.plan.map { it.id }))
    }

    @Test fun thePathRunsFromYouThroughTheStopsStillToVisitInOrder() = runBlocking {
        val t = trip(stop("A", 3.0, StopState.PENDING), stop("B", 0.5, StopState.DONE), stop("C", 1.0, StopState.PENDING))
        val stops = tripPathStops(t)
        assertEquals(listOf("A", "C"), stops.map { it.id })
        val route = routing.multiRoute(at(0.0), stops.map { it.position }, t.mode.routeMode())
        val view = pathView(route, hasOrigin = true, stops)!!
        assertEquals(listOf("You" to "A", "A" to "C"), view.legs.map { it.from to it.to })
        assertEquals(3_000.0, view.legs[0].distanceM, 2.0)
        assertEquals(2_000.0, view.legs[1].distanceM, 2.0)
        assertEquals(5_000.0, view.totalM, 4.0)
        assertEquals("Straight line (offline)", view.label)
        // On the map: PATH overlays in the same order.
        val overlays = pathOverlays(route)
        assertEquals(List(3) { Overlay.Kind.PATH }, overlays.map { it.kind })
        assertEquals(listOf(at(0.0), at(3.0), at(1.0)).map { it.lat to it.lon }, overlays.map { it.lat to it.lon })
    }

    @Test fun withNoFixThePathStartsAtTheFirstStopAndAStaleLineIsNotShown() = runBlocking {
        val stops = planPathStops(listOf(draft("A", 3.0), StopDraft("x", at(1.0).lat, at(1.0).lon)))
        assertEquals(listOf("A", "Stop 2"), stops.map { it.name })
        val route = routing.multiRoute(null, stops.map { it.position }, RouteMode.RAIL)
        val view = pathView(route, hasOrigin = false, stops)!!
        assertEquals(listOf("A" to "Stop 2"), view.legs.map { it.from to it.to })
        assertEquals("Rail: straight line (no rail routing)", view.label)
        // A line computed for other stops (one frame behind an edit) is not shown.
        assertNull(pathView(route, hasOrigin = true, stops))
        assertNull(pathView(null, hasOrigin = false, stops))
        assertEquals(emptyList(), pathOverlays(null))
    }

    @Test fun theTripModeMapsToItsRoutingProfile() {
        assertEquals(
            listOf(RouteMode.WALK, RouteMode.CYCLE, RouteMode.DRIVE, RouteMode.RAIL),
            listOf(TravelMode.WALK, TravelMode.CYCLE, TravelMode.ROAD, TravelMode.RAIL).map { it.routeMode() },
        )
    }

    private fun stop(id: String, km: Double, state: StopState, doneAt: Long? = null) = at(km).let {
        TripService.Companion.StopStatus(id, id, it.lat, it.lon, state, null, emptyList(), listOf(500.0), 1, StopPrompt.NONE, doneAt)
    }

    private fun trip(vararg stops: TripService.Companion.StopStatus) = TripService.Companion.Status(
        lat = stops.first().lat,
        lon = stops.first().lon,
        label = "Errand",
        armedRadiiM = listOf(500.0),
        allRadiiM = listOf(500.0),
        mode = TravelMode.WALK,
        errand = true,
        stops = stops.toList(),
    )
}
