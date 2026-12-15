package io.github.vedantjoshi23.kairos

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import io.github.vedantjoshi23.kairos.feature.trip.domain.PreflightItem
import io.github.vedantjoshi23.kairos.feature.trip.platform.ErrandIntents
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService
import io.github.vedantjoshi23.kairos.feature.trip.ui.EditAlarmsSheet
import io.github.vedantjoshi23.kairos.feature.trip.ui.EditableAlarm
import io.github.vedantjoshi23.kairos.feature.trip.ui.EditableStop
import io.github.vedantjoshi23.kairos.feature.trip.ui.PlanContext
import io.github.vedantjoshi23.kairos.feature.trip.ui.StopAlarmEdit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/*
 * Edit alarms during a trip (UX-15; FEAT-ARRIVAL-ALARM §3). The edit goes to the trip service as
 * an intent, and the session takes it whole or refuses it whole (a cap, a stale stop), so the
 * trip is never left half edited. The app then checks the trip's status shows every alarm as
 * sent, and a dialog says so when it does not (Law 1), as for a stop added mid-trip.
 */

/** Alarm edits sent to the running trip: what its status must show for them to count as saved. */
data class AwaitedAlarms(val edits: List<StopAlarmEdit>) {
    override fun toString(): String = "AwaitedAlarms(stops=${edits.size})" // distances are the user's data: never logged
}

/** The words and the test of the alarm-edit check. */
object AlarmEditText {
    const val NOT_SAVED = "Couldn't save your alarm changes. Check the alarms on the trip card, then try again."

    /** True once every stop in [awaited] arms exactly the alarms and distances that were sent. */
    fun landed(awaited: AwaitedAlarms, stops: List<TripService.Companion.StopStatus>): Boolean =
        awaited.edits.all { e ->
            val s = stops.firstOrNull { it.id == e.stopId } ?: return@all false
            val sent = e.alarmIds.zip(e.radiiM).toSet()
            s.armedAlarmIds.zip(s.armedRadiiM).toSet() == sent
        }

    /** The armed alarms of the live stops, for the sheet; a stop with none armed has nothing to edit. */
    fun editable(trip: TripService.Companion.Status): List<EditableStop> = trip.stops
        .filter { it.armedAlarmIds.isNotEmpty() && it.armedAlarmIds.size == it.armedRadiiM.size }
        .map { s -> EditableStop(s.id, s.name, s.lat, s.lon, s.armedAlarmIds.zip(s.armedRadiiM).map { (id, r) -> EditableAlarm(id, r, r) }) }
}

@Composable
fun AlarmEditCheck(state: ErrandUiState) {
    state.alarmsFailure?.let { text ->
        AlertDialog(
            onDismissRequest = { state.alarmsFailure = null },
            title = { Text("Alarms not changed") },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = { state.alarmsFailure = null }) { Text("OK") } },
        )
    }
    val awaited = state.awaitingAlarms ?: return
    LaunchedEffect(awaited) {
        val landed = withTimeoutOrNull(CHECK_MS) { TripService.status.first { s -> s != null && AlarmEditText.landed(awaited, s.stops) } } != null
        if (state.awaitingAlarms == awaited) state.awaitingAlarms = null
        if (!landed) state.alarmsFailure = AlarmEditText.NOT_SAVED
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
    EditAlarmsSheet(
        stops = AlarmEditText.editable(trip),
        context = context,
        mode = trip.mode,
        onSave = { edits ->
            state.awaitingAlarms = AwaitedAlarms(edits)
            edits.forEach { e ->
                sendToTrip(ctx, ErrandIntents.editAlarms(ctx, e.stopId, e.alarmIds, e.radiiM, e.triggerModes.map { it.name }))
            }
            state.sheet = null
        },
        onFix = onFix,
        onBack = { state.sheet = null },
    )
}

private const val CHECK_MS = 5_000L
