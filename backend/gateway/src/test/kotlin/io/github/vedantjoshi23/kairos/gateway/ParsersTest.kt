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
}
