package io.github.vedantjoshi23.kairos

import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmTriggerMode
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopPrompt
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopState
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService
import io.github.vedantjoshi23.kairos.feature.trip.ui.StopAlarmEdit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** UX-15 (Law 1): an alarm edit counts as saved only when the trip's status shows exactly what was sent. */
class AlarmEditCheckTest {
    private fun stop(id: String, ids: List<String>, radii: List<Double>) = TripService.Companion.StopStatus(
        id = id, name = id, lat = 19.0, lon = 72.8, state = StopState.PENDING, note = null, items = emptyList(),
        armedRadiiM = radii, alarmCount = radii.size, prompt = StopPrompt.NONE, armedAlarmIds = ids,
    )

    private fun edit(stopId: String, ids: List<String>, radii: List<Double>) =
        StopAlarmEdit(stopId, ids, radii, ids.map { AlarmTriggerMode.RADIUS })

    @Test fun theStatusShowingEveryAlarmAsSentIsSaved() {
        val sent = AwaitedAlarms(listOf(edit("s1", listOf("a", "b"), listOf(2_000.0, 500.0))))
        assertTrue(AlarmEditText.landed(sent, listOf(stop("s1", listOf("b", "a"), listOf(500.0, 2_000.0)))))
    }

    @Test fun anOldDistanceOrAnAlarmThatWasNotRemovedIsNotSaved() {
        val sent = AwaitedAlarms(listOf(edit("s1", listOf("a"), listOf(1_000.0))))
        assertFalse(AlarmEditText.landed(sent, listOf(stop("s1", listOf("a"), listOf(2_000.0)))))
        assertFalse(AlarmEditText.landed(sent, listOf(stop("s1", listOf("a", "b"), listOf(1_000.0, 500.0)))))
    }

    @Test fun aStopThatIsGoneIsNotSaved() {
        val sent = AwaitedAlarms(listOf(edit("s1", listOf("a"), listOf(1_000.0))))
        assertFalse(AlarmEditText.landed(sent, emptyList()))
    }

    @Test fun everyStopSentMustLand() {
        val sent = AwaitedAlarms(listOf(edit("s1", listOf("a"), listOf(1_000.0)), edit("s2", listOf("c"), listOf(300.0))))
        assertFalse(AlarmEditText.landed(sent, listOf(stop("s1", listOf("a"), listOf(1_000.0)), stop("s2", listOf("c"), listOf(900.0)))))
    }

    @Test fun onlyStopsWithArmedAlarmsCanBeEdited() {
        val trip = TripService.Companion.Status(
            lat = 19.0,
            lon = 72.8,
            label = "x",
            armedRadiiM = listOf(1_000.0),
            allRadiiM = listOf(1_000.0),
            mode = TravelMode.WALK,
            stops = listOf(stop("s1", listOf("a"), listOf(1_000.0)), stop("s2", emptyList(), emptyList())),
        )
        val editable = AlarmEditText.editable(trip)
        assertEquals(listOf("s1"), editable.map { it.id })
        assertEquals(listOf("a"), editable.single().alarms.map { it.id })
        assertFalse(editable.single().alarms.single().changed)
    }
}
