package io.github.vedantjoshi23.kairos

import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.map.platform.Overlay
import io.github.vedantjoshi23.kairos.feature.routing.api.MultiRoute
import io.github.vedantjoshi23.kairos.feature.routing.api.RouteLeg
import io.github.vedantjoshi23.kairos.feature.routing.api.RouteMode
import io.github.vedantjoshi23.kairos.feature.routing.api.RouteSource
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The road line through app/ (slice R1; FEAT-ROUTE-PREVIEW v1.1.0 §3): the stops a running
 * trip's line goes through, when the disclosure must come first, the held origin that keeps a
 * walk along the line from asking again, and the road legs with their estimates.
 */
class RouteLineTest {
    private val you = LatLng(23.0225, 72.5714)
    private val ankleshwar = LatLng(21.6266, 73.0153)

    @Test fun aSingleDestinationTripRunsTheLineToItsDestination() {
        val t = TripService.Companion.Status(ankleshwar.lat, ankleshwar.lon, "Ankleshwar Junction", listOf(2_000.0), listOf(2_000.0), TravelMode.ROAD)
        val stops = activeTripPathStops(t)
        assertEquals(listOf("Ankleshwar Junction"), stops.map { it.name })
        assertEquals(ankleshwar, stops.single().position)
    }

    @Test fun onlyARoadModeWithTwoPointsWantsTheRoadRouter() {
        val one = listOf(PathStop("a", "A", ankleshwar))
        assertTrue(wantsRoadRoute(one, RouteMode.DRIVE, hasFix = true))
        assertFalse(wantsRoadRoute(one, RouteMode.DRIVE, hasFix = false))
        assertFalse(wantsRoadRoute(one, RouteMode.RAIL, hasFix = true))
        assertFalse(wantsRoadRoute(emptyList(), RouteMode.WALK, hasFix = true))
        assertTrue(wantsRoadRoute(one + PathStop("b", "B", you), RouteMode.CYCLE, hasFix = false))
    }

    @Test fun theOriginIsHeldUntilTheStopsChangeButAStraightLineFollowsTheFix() {
        val origin = PathOrigin()
        assertEquals(null, origin.of(null, followsFix = false))
        assertEquals(you, origin.of(you, followsFix = false), "the first fix sets it")
        val nearby = LatLng(you.lat + 0.0005, you.lon) // about 55 m
        assertEquals(you, origin.of(nearby, followsFix = false), "a small move doesn't ask again")
        assertEquals(ankleshwar, origin.of(ankleshwar, followsFix = false), "a move past the tolerance anchors the line at You again (bug 7)")
        assertEquals(ankleshwar, origin.of(null, followsFix = false), "no fix keeps the held origin")
        assertEquals(ankleshwar, PathOrigin().of(ankleshwar, followsFix = true))
    }

    /** DIV-028 R1: during a trip the origin is held, so the live position is not sent to the gateway every 150 m. */
    @Test fun duringATripTheOriginIsHeldWhateverTheDistance() {
        val held = PathOrigin()
        assertEquals(you, held.of(you, followsFix = false, reanchor = false))
        assertEquals(you, held.of(ankleshwar, followsFix = false, reanchor = false), "a fix 300 m or more away returns the held origin")
        val free = PathOrigin()
        assertEquals(you, free.of(you, followsFix = false, reanchor = true))
        assertEquals(ankleshwar, free.of(ankleshwar, followsFix = false, reanchor = true), "with no trip the fix re-anchors")
    }

    @Test fun aRoadRouteShowsLegEstimatesAttributionAndDrawsItsGeometrySolid() {
        val stops = listOf(PathStop("destination", "Ankleshwar Junction", ankleshwar))
        val geometry = listOf(you, LatLng(22.3, 73.18), ankleshwar)
        val route = MultiRoute(listOf(you, ankleshwar), listOf(RouteLeg(208_000.0, 10_800.0)), RouteSource.ROAD, "By road (car estimate)", geometry, "Route by OSRM")
        assertTrue(startsAtYou(route, stops))
        val view = pathView(route, startsAtYou(route, stops), stops)!!
        assertEquals("You" to "Ankleshwar Junction", view.legs.single().let { it.from to it.to })
        assertEquals("3 h 0 min", view.legs.single().eta)
        assertEquals("3 h 0 min", view.totalEta)
        assertEquals("Route by OSRM", view.attribution)
        val overlays = pathOverlays(route)
        assertEquals(List(3) { Overlay.Kind.ROAD_PATH }, overlays.map { it.kind })
        assertEquals(geometry.map { it.lat to it.lon }, overlays.map { it.lat to it.lon })
        // A previewed road route is solid too; Rail's straight preview stays dashed.
        assertEquals(Overlay.Kind.ROAD_PATH, lineOverlays(geometry, null, routeIsRoad = true).first().kind)
        assertEquals(Overlay.Kind.PATH, lineOverlays(geometry, null).first().kind)
    }
}
