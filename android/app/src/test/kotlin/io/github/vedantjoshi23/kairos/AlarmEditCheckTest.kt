package io.github.vedantjoshi23.kairos

import io.github.vedantjoshi23.kairos.feature.trip.domain.StopPrompt
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopState
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import io.github.vedantjoshi23.kairos.feature.trip.platform.AlarmEditResult
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/** UX-15 (Law 1): the service's answer, not a comparison of armed sets, decides whether an alarm save failed. */
class AlarmEditCheckTest {
    private fun stop(id: String, ids: List<String>, radii: List<Double>) = TripService.Companion.StopStatus(
        id = id, name = id, lat = 19.0, lon = 72.8, state = StopState.PENDING, note = null, items = emptyList(),
        armedRadiiM = radii, alarmCount = radii.size, prompt = StopPrompt.NONE, armedAlarmIds = ids,
    )

    @Test fun aRefusedSaveShowsTheFailureOnceAndAnAcceptedOneNever() {
        val refused = AlarmEditResult("r1", accepted = false, stopIds = listOf("s1"))
        assertEquals(AlarmEditText.NOT_SAVED, AlarmEditText.failureFor(refused, null))
        // Already shown (for example before a rotation): not again.
        assertNull(AlarmEditText.failureFor(refused, "r1"))
        assertEquals(AlarmEditText.NOT_SAVED, AlarmEditText.failureFor(refused, "older"))
        assertNull(AlarmEditText.failureFor(AlarmEditResult("r2", accepted = true, stopIds = listOf("s1")), null))
        assertNull(AlarmEditText.failureFor(null, null))
    }

    @Test fun anAcceptedSaveIsNotJudgedByTheArmedSetSoARingingAlarmCannotMakeItFail() {
        // The service said accepted; whatever the stops now show (an alarm may have just started ringing), no failure.
        val accepted = AlarmEditResult("r3", accepted = true, stopIds = listOf("s1"))
        assertNull(AlarmEditText.failureFor(accepted, null))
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
