package io.github.vedantjoshi23.kairos.feature.location.domain

import io.github.vedantjoshi23.kairos.core.kernel.Geo
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The debug simulator drives through every remaining stop in order (KC-176; owner device test). */
class SimulatedRouteTest {
    private val base = LatLng(-45.0, 170.0)

    private fun north(m: Double) = LatLng(base.lat + m / 111_195.0, base.lon)

    private fun near(expected: LatLng, actual: LatLng, toleranceM: Double = 1.0) =
        assertTrue(Geo.distanceMeters(expected, actual) <= toleranceM, "off by ${Geo.distanceMeters(expected, actual)} m")

    /** Stops A at 1 km, B at 2 km and C at 3 km north, driven at 100 m/s. */
    private fun route(minDwellMs: Long = 5_000) = SimulatedRoute(base, listOf(north(1_000.0), north(2_000.0), north(3_000.0)), 100.0, minDwellMs)

    @Test fun drivesInAStraightLineAtTheChosenSpeed() {
        val r = route()
        near(base, r.positionAt(0))
        near(north(500.0), r.positionAt(5_000))
        assertEquals(0, r.currentStop)
        assertFalse(r.arrived)
    }

    @Test fun waitsAtAStopThenDrivesOnToTheNext() {
        val r = route()
        r.positionAt(0)
        near(north(1_000.0), r.positionAt(10_000))
        // Waits at A for the dwell, though nothing holds it there.
        near(north(1_000.0), r.positionAt(12_000))
        assertEquals(0, r.currentStop)
        r.positionAt(15_000) // dwell over: leaves A
        assertEquals(1, r.currentStop)
        near(north(1_500.0), r.positionAt(20_000))
    }

    @Test fun holdsWhileTheStopsAlarmRingsAndGoesOnOnceItIsDismissed() {
        val r = route()
        var ringing = true
        val holdAt: (Int) -> Boolean = { it == 0 && ringing }
        r.positionAt(0, holdAt)
        r.positionAt(10_000, holdAt)
        near(north(1_000.0), r.positionAt(60_000, holdAt))
        assertEquals(0, r.currentStop)
        ringing = false // dismissed
        r.positionAt(61_000, holdAt)
        assertEquals(1, r.currentStop)
        near(north(1_100.0), r.positionAt(62_000, holdAt))
    }

    @Test fun visitsEveryStopInOrderAndStaysAtTheLast() {
        val r = route(minDwellMs = 0)
        val visited = mutableListOf<Int>()
        var now = 0L
        repeat(200) {
            r.positionAt(now)
            if (visited.lastOrNull() != r.currentStop) visited += r.currentStop
            now += 1_000
        }
        assertEquals(listOf(0, 1, 2), visited)
        assertTrue(r.arrived)
        near(north(3_000.0), r.positionAt(now + 600_000, { false }))
    }

    @Test fun aStopAtTheStartIsReachedAtOnce() {
        val r = SimulatedRoute(base, listOf(base, north(1_000.0)), 100.0, minDwellMs = 0)
        near(base, r.positionAt(0))
        assertEquals(0, r.currentStop)
        r.positionAt(1_000)
        assertEquals(1, r.currentStop)
    }

    @Test fun oneStopIsTheOldBehaviourDriveThereAndStay() {
        val r = SimulatedRoute(base, listOf(north(200.0)), 100.0)
        r.positionAt(0)
        near(north(200.0), r.positionAt(2_000))
        assertTrue(r.arrived)
        near(north(200.0), r.positionAt(3_600_000))
    }

    @Test fun twoCollectorsShareOneJourney() {
        val r = route()
        r.positionAt(0)
        r.positionAt(2_000)
        // A second collector asking at the same moment does not move the traveller on.
        near(r.positionAt(2_000), north(200.0))
        near(north(300.0), r.positionAt(3_000))
    }

    @Test fun aClockGoingBackwardsDoesNotMoveBackwards() {
        val r = route()
        r.positionAt(5_000)
        r.positionAt(7_000)
        near(north(200.0), r.positionAt(6_000))
    }

    @Test fun refusesAnEmptyRouteOrNoSpeed() {
        assertFailsWith<IllegalArgumentException> { SimulatedRoute(base, emptyList(), 10.0) }
        assertFailsWith<IllegalArgumentException> { SimulatedRoute(base, listOf(north(1.0)), 0.0) }
    }
}
