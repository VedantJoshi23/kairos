package io.github.vedantjoshi23.kairos

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import io.github.vedantjoshi23.kairos.feature.trip.domain.PreflightItem
import io.github.vedantjoshi23.kairos.feature.trip.platform.AlarmEditPart
import io.github.vedantjoshi23.kairos.feature.trip.platform.AlarmEditRequest
import io.github.vedantjoshi23.kairos.feature.trip.platform.AlarmEditResult
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.AlarmEditNotice
import io.github.vedantjoshi23.kairos.feature.trip.ui.EditAlarmsSheet
import io.github.vedantjoshi23.kairos.feature.trip.ui.EditableAlarm
import io.github.vedantjoshi23.kairos.feature.trip.ui.EditableStop
import io.github.vedantjoshi23.kairos.feature.trip.ui.PlanContext
import kotlinx.coroutines.delay
import java.util.UUID

/*
 * Edit alarms during a trip (UX-15; FEAT-ARRIVAL-ALARM §3). One save is one intent for every changed stop:
 * the session applies all of it or none (DIV-025 item 4). The service writes the outcome into the trip's
 * status (item 2), so "Alarms not changed" comes from the service and survives an activity recreation. The
 * app never compares armed sets itself: that raced with an alarm ringing just after a good save (item 3).
 */

/** The words and the decision of the alarm-edit check. */
object AlarmEditText {
    const val NOT_SAVED = "Couldn't save your alarm changes. Check the alarms on the trip card, then try again."

    /**
     * The message to show for the service's latest outcome, or null: only a refused save, and only once per
     * request ([shownId] is the last one already shown).
     */
    fun failureFor(last: AlarmEditResult?, shownId: String?): String? =
        if (last != null && !last.accepted && last.requestId != shownId) NOT_SAVED else null

    /** The armed alarms of the live stops, for the sheet; a stop with none armed has nothing to edit. */
    fun editable(trip: TripService.Companion.Status): List<EditableStop> = trip.stops
        .filter { it.armedAlarmIds.isNotEmpty() && it.armedAlarmIds.size == it.armedRadiiM.size }
        .map { s -> EditableStop(s.id, s.name, s.lat, s.lon, s.armedAlarmIds.zip(s.armedRadiiM).map { (id, r) -> EditableAlarm(id, r, r) }) }
}

@Composable
fun AlarmEditCheck(state: ErrandUiState) {
    val ctx = LocalContext.current
    state.alarmsFailure?.let { text ->
        AlertDialog(
            onDismissRequest = { state.alarmsFailure = null },
            title = { Text("Alarms not changed") },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = { state.alarmsFailure = null }) { Text("OK") } },
        )
    }
    // Saved across a recreation, so a dismissed answer is not shown again after a rotation.
    var shownId by rememberSaveable { mutableStateOf<String?>(null) }
    val last = TripService.status.collectAsState().value?.lastAlarmEdit
    LaunchedEffect(last) {
        if (last == null || last.requestId == shownId) return@LaunchedEffect
        AlarmEditText.failureFor(last, shownId)?.let { state.alarmsFailure = it }
        shownId = last.requestId
        if (state.awaitingAlarms == last.requestId) state.awaitingAlarms = null
        AlarmEditNotice.clear(ctx)
    }
    // A backstop: no answer at all (the service did not get the intent) is a failure too (Law 1).
    val awaited = state.awaitingAlarms
    LaunchedEffect(awaited) {
        if (awaited == null) return@LaunchedEffect
        delay(ANSWER_MS)
        if (state.awaitingAlarms == awaited) {
            state.awaitingAlarms = null
            state.alarmsFailure = AlarmEditText.NOT_SAVED
        }
    }
}

/** The "Edit alarms" sheet for the running trip: Save sends each changed stop's alarm list to the service. */
@Composable
internal fun EditAlarmsHost(
    state: ErrandUiState,
    trip: TripService.Companion.Status,
    context: PlanContext,
    onFix: (PreflightItem) -> Unit,
) {
    val ctx = LocalContext.current
    val editable = AlarmEditText.editable(trip)
    // Every alarm has rung or been done: nothing is left to edit (DIV-025 item 5).
    if (editable.isEmpty()) {
        LaunchedEffect(Unit) { state.sheet = null }
        return
    }
    EditAlarmsSheet(
        stops = editable,
        context = context,
        mode = trip.mode,
        onSave = { edits ->
            val requestId = UUID.randomUUID().toString()
            state.awaitingAlarms = requestId
            val parts = edits.map { e -> AlarmEditPart(e.stopId, e.alarmIds, e.radiiM, e.triggerModes.map { it.name }) }
            sendToTrip(ctx, AlarmEditRequest.intent(ctx, requestId, parts))
            state.sheet = null
        },
        onFix = onFix,
        onBack = { state.sheet = null },
    )
}

/** How long the service has to answer a save before the app says it did not arrive. */
private const val ANSWER_MS = 10_000L
