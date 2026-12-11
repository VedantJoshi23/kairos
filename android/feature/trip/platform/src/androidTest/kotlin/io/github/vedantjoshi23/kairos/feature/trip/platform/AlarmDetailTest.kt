package io.github.vedantjoshi23.kairos.feature.trip.platform

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.vedantjoshi23.kairos.core.kernel.AlarmId
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmScreenText
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlertKind
import io.github.vedantjoshi23.kairos.feature.trip.domain.RingingCard
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopId
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.AlertText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

/**
 * QA F2: with A done and the user at C, C's alarm screen read "Within 500 m of B" and
 * "1 more alarm armed (500 m)": the detail used the trip's next stop (B), not the stop ringing.
 * The detail lines come from the ringing alarm's own stop.
 */
@RunWith(AndroidJUnit4::class)
class AlarmDetailTest {
    private fun card(stop: String, alarm: String) = RingingCard(
        alarmId = AlarmId(alarm),
        stopId = StopId(stop),
        stopName = stop,
        alarmName = "500 m alarm",
        description = null,
        radiusM = 500.0,
        note = null,
        items = emptyList(),
    )

    /** An errand whose next stop is B, with B still armed and C ringing. */
    private fun errand(ringing: List<RingingCard>) = TripService.Companion.Status(
        lat = 0.0,
        lon = 0.0,
        label = "B",
        armedRadiiM = listOf(500.0),
        allRadiiM = listOf(500.0, 500.0, 500.0),
        mode = TravelMode.WALK,
        errand = true,
        nextStopId = "B",
        ringing = ringing,
    )

    private fun shown(alarm: String) = AlarmShown(AlertKind.ARRIVAL, alarm, 500.0, null, "500 m alarm · C", null)

    @Test
    fun theDetailNamesTheStopThatRingsNotTheNextStop() {
        val c = card("C", "c-alarm")
        val detail = legacyDetail(shown("c-alarm"), errand(listOf(c)))
        assertEquals(AlarmScreenText.detail(c, null), detail)
        assertEquals("Within 500 m of C", detail)
        assertFalse(detail.contains("B"))
        assertFalse("B's alarm is not C's", detail.contains("more alarm armed"))
    }

    @Test
    fun anErrandAlarmWithoutItsCardNamesNoStop() {
        val detail = legacyDetail(shown("c-alarm"), errand(emptyList()))
        assertEquals(AlertText.body(AlertKind.ARRIVAL), detail)
    }

    @Test
    fun aOneStopTripStillReadsWithinTheDestination() {
        val one = errand(emptyList()).copy(errand = false, label = "Home", armedRadiiM = emptyList(), allRadiiM = listOf(500.0))
        assertEquals("Within 500 m of Home", legacyDetail(shown("x"), one))
    }
}
