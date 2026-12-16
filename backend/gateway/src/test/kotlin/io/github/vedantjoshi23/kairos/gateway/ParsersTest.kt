package io.github.vedantjoshi23.kairos.gateway

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ParsersTest {
    @Test fun photonFeaturesBecomePlaces() {
        val place = parsePhoton(PHOTON_ONE)!!.single()
        assertEquals(PlaceDto("New Delhi", "Delhi, India", 28.6328, 77.2195, "railway", "station"), place)
        assertEquals(emptyList<PlaceDto>(), parsePhoton(PHOTON_EMPTY))
        assertNull(parsePhoton("<html>"))
    }

    @Test fun aStreetAddressNamesAPlaceWithoutAName() {
        val text = """{"features":[{"geometry":{"coordinates":[1.5,2.5]},"properties":{"street":"Main St","housenumber":"4","city":"X"}},{"geometry":{}}]}"""
        assertEquals(listOf(PlaceDto("Main St 4", "X", 2.5, 1.5)), parsePhoton(text))
    }

    @Test fun theLocalityTellsSameNamedStationsApart() {
        val text = """{"features":[{"geometry":{"coordinates":[72.84,19.12]},"properties":{"name":"Andheri","locality":"Andheri West","city":"Mumbai","osm_key":"railway","osm_value":"station"}}]}"""
        assertEquals(listOf(PlaceDto("Andheri", "Andheri West, Mumbai", 19.12, 72.84, "railway", "station")), parsePhoton(text))
    }

    @Test fun nominatimReverse() {
        assertEquals(PlaceDto("Janpath", "Janpath, New Delhi, Delhi, India", 28.6139, 77.209, "highway", "residential"), parseNominatim(NOMINATIM_ONE))
        assertNull(parseNominatim("""{"error":"Unable to geocode"}"""))
    }

    @Test fun osrmAnswers() {
        val route = assertIs<OsrmParsed.Route>(parseOsrm(OSRM_OK)).result
        assertEquals(1234.5, route.distanceM)
        assertEquals(listOf(28.6139, 77.209), route.geometry.first())
        assertEquals(OsrmParsed.NoRoute, parseOsrm(OSRM_NO_ROUTE))
        assertEquals(OsrmParsed.Invalid, parseOsrm("""{"code":"InvalidQuery"}"""))
        assertEquals(OsrmParsed.Invalid, parseOsrm("nope"))
    }

    @Test fun longLinesAreThinnedKeepingBothEnds() {
        val points = (0 until 5_000).toList()
        val thinned = thin(points, 1_000)
        assertTrue(thinned.size <= 1_000, "size ${thinned.size}")
        assertEquals(0, thinned.first())
        assertEquals(4_999, thinned.last())
        assertEquals(points.take(10), thin(points.take(10), 1_000))
    }

    @Test fun aTripAnswerBecomesTheOrderOfVisit() {
        assertEquals(OsrmTripParsed.Order(listOf(0, 3, 1, 2)), parseOsrmTrip(OSRM_TRIP, 4))
        assertEquals(OsrmTripParsed.NoTrip, parseOsrmTrip(OSRM_NO_TRIPS, 4))
        assertEquals(OsrmTripParsed.Invalid, parseOsrmTrip(OSRM_TRIP, 5), "a missing point is not an order")
        assertEquals(OsrmTripParsed.Invalid, parseOsrmTrip("<html>", 4))
        val split = OSRM_TRIP.replace("\"waypoint_index\":1,\"trips_index\":0", "\"waypoint_index\":1,\"trips_index\":1")
        assertEquals(OsrmTripParsed.NoTrip, parseOsrmTrip(split, 4), "points in two trips cannot be one errand")
    }

    @Test fun aRouteThroughSeveralPointsKeepsItsLegs() {
        val route = assertIs<OsrmParsed.Route>(parseOsrm(OSRM_MULTI)).result
        assertEquals(listOf(LegDto(1000.0, 800.0), LegDto(2000.0, 1600.0), LegDto(3000.0, 2400.0)), route.legs)
        assertEquals(listOf(18.922, 72.8258), route.geometry.first())
    }

    /** Bug 9: Photon's own bias is weak, so results near the (coarse) bias come first, each group in Photon's order. */
    @Test fun nearResultsComeFirstAndTheAnswerIsCutToTheLimit() {
        val toronto = PlaceDto("Iskcon", "Toronto", 43.65, -79.38)
        val belagavi = PlaceDto("ISKCON", "Belagavi", 15.85, 74.5)
        val juhu = PlaceDto("ISKCON Juhu Temple", "Mumbai", 19.1, 72.83)
        val mumbai = PlaceDto("ISKCON", "Mumbai", 19.08, 72.88)
        val answer = listOf(toronto, mumbai, belagavi, juhu)
        assertEquals(listOf(mumbai, juhu, toronto, belagavi), localFirst(answer, Point(19.08, 72.88), 4))
        assertEquals(listOf(mumbai, toronto, belagavi), localFirst(answer, Point(19.08, 72.88), 3), "two places stay for far results")
        assertEquals(listOf(toronto, mumbai), localFirst(answer, null, 2), "no bias: Photon's order stands")
    }

    /** DIV-028 R4: far results keep min(2, far) of the last places; fewer far than slots, near fills the rest. */
    @Test fun farResultsKeepTheLastPlacesOfTheLimit() {
        val bias = Point(19.08, 72.88)
        val near = (1..30).map { PlaceDto("Andheri $it", "Mumbai", 19.08 + it * 0.0001, 72.88) }
        val city = PlaceDto("Andheri", "Ludhiana", 30.9, 75.85)
        val answer = near.take(5) + city + near.drop(5)
        // Rule: limit 8, one far result -> limit - min(2, 1) = 7 near, then the far city.
        assertEquals(near.take(7) + city, localFirst(answer, bias, 8))
        val city2 = PlaceDto("Andheri", "Jaipur", 26.9, 75.8)
        assertEquals(near.take(6) + listOf(city, city2), localFirst(answer + city2, bias, 8))
        assertEquals(near.take(3) + city, localFirst(near.take(3) + city, bias, 8), "short answer: nothing dropped")
    }
}
