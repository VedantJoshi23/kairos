package io.github.vedantjoshi23.kairos.feature.routing.domain

import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.routing.api.GuidanceBanner
import io.github.vedantjoshi23.kairos.feature.routing.api.GuidanceState
import io.github.vedantjoshi23.kairos.feature.routing.api.ManeuverIcon
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GuidanceSupportTest {
    @Test fun polylineRoundTripsAtSixDecimals() {
        val points = listOf(LatLng(18.922104, 72.825425), LatLng(18.919199, 72.825393), LatLng(-33.868820, 151.209296))
        val decoded = Polyline6.decode(Polyline6.encode(points))
        assertEquals(points.size, decoded.size)
        points.zip(decoded).forEach { (a, b) ->
            assertEquals(a.lat, b.lat, 1e-6)
            assertEquals(a.lon, b.lon, 1e-6)
        }
    }

    @Test fun polylineKeepsSignsAndLargeValues() {
        val p = Polyline6.decode(Polyline6.encode(listOf(LatLng(38.5, -120.2), LatLng(40.7, -120.95))))
        assertEquals(38.5, p[0].lat, 1e-6)
        assertEquals(-120.95, p[1].lon, 1e-6)
    }

    @Test fun anEmptyOrBrokenPolylineNeverThrows() {
        assertTrue(Polyline6.decode("").isEmpty())
        // A latitude with no longitude, and a value cut short.
        assertTrue(Polyline6.decode("_p~iF").size <= 1)
        assertTrue(Polyline6.decode("~").isEmpty())
    }

    @Test fun distancesAreRoundedForTheHeadline() {
        assertEquals("30 m", GuidanceText.distance(32.0))
        assertEquals("0 m", GuidanceText.distance(2.0))
        assertEquals("100 m", GuidanceText.distance(104.0))
        assertEquals("350 m", GuidanceText.distance(349.0))
        assertEquals("1.2 km", GuidanceText.distance(1234.0))
        assertEquals("24 km", GuidanceText.distance(23_900.0))
    }

    @Test fun reroutePausedNamesTheStopAndTheStraightLine() {
        assertEquals("Reroute paused. Follow the line or head to Grocer A (1.2 km straight-line)", GuidanceText.reroutePaused("Grocer A", 1234.0))
        assertEquals("Reroute paused. Follow the line or head to the next stop", GuidanceText.reroutePaused(null, null))
    }

    @Test fun theGateAllowsOneRequestPerThirtySecondsAndThirtyPerHour() {
        var now = 0L
        val gate = RerouteGate { now }
        assertTrue(gate.mayReroute())
        gate.noteRequest()
        assertFalse(gate.mayReroute())
        assertTrue(gate.mayStart())
        now = 29_999
        assertFalse(gate.mayReroute())
        now = 30_000
        assertTrue(gate.mayReroute())
        repeat(29) { gate.noteRequest() }
        assertFalse(gate.mayStart())
        now = 3_600_000
        assertTrue(gate.mayStart())
    }

    @Test fun busyPausesForRetryAfterButAtLeastTheGapAndAtMostAnHour() {
        var now = 0L
        val gate = RerouteGate { now }
        gate.noteBusy(90)
        now = 89_999
        assertFalse(gate.mayStart())
        now = 90_000
        assertTrue(gate.mayStart())
        gate.noteBusy(1)
        now = 90_000 + 29_999
        assertFalse(gate.mayStart())
        gate.noteBusy(999_999)
        now += 3_599_000
        assertFalse(gate.mayStart())
        now += 2_000
        assertTrue(gate.mayStart())
    }

    @Test fun theStateNeverPrintsPositions() {
        val s = GuidanceState(position = LatLng(19.07, 72.87), line = listOf(LatLng(19.0, 72.8)))
        assertFalse(s.toString().contains("19.07"))
        assertFalse(s.toString().contains("72.87"))
        assertFalse(TestRoutes.stopA.toString().contains("Grocer"))
    }

    @Test fun arrowsFollowTheModifier() {
        assertEquals(90, iconOf("turn", "right").turnDegrees)
        assertEquals(-135, iconOf("turn", "sharp left").turnDegrees)
        assertEquals(45, iconOf("turn", "slight right").turnDegrees)
        assertEquals(-45, iconOf("turn", "slight left").turnDegrees)
        assertEquals(135, iconOf("turn", "sharp right").turnDegrees)
        assertEquals(180, iconOf("turn", "uturn").turnDegrees)
        assertEquals(0, iconOf("continue", null).turnDegrees)
        assertTrue(iconOf("arrive", null).arrival)
        assertFalse(iconOf(null, null).arrival)
    }

    @Test fun theAnnouncementNeverHoldsTheDistance() {
        val b = GuidanceBanner("350 m", "Turn left", null, null, ManeuverIcon(-90), true)
        assertEquals("Turn left", b.announcement)
        assertNull(b.secondary)
    }
}
