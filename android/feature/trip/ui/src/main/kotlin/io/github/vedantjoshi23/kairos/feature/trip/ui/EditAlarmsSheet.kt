package io.github.vedantjoshi23.kairos.feature.trip.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.vedantjoshi23.kairos.core.designsystem.KairosIcons
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmTriggerMode
import io.github.vedantjoshi23.kairos.feature.trip.domain.ArrivalPolicy
import io.github.vedantjoshi23.kairos.feature.trip.domain.DistanceFormat
import io.github.vedantjoshi23.kairos.feature.trip.domain.PlanRules
import io.github.vedantjoshi23.kairos.feature.trip.domain.Preflight
import io.github.vedantjoshi23.kairos.feature.trip.domain.PreflightItem
import io.github.vedantjoshi23.kairos.feature.trip.domain.RadiusPolicy
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopRules
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import java.util.UUID

/**
 * One armed alarm of a running trip, as "Edit alarms" shows it (UX-15). [originalM] is its
 * distance when the sheet opened, or null for an alarm added here.
 */
data class EditableAlarm(val id: String, val meters: Double, val originalM: Double?) {
    val changed: Boolean get() = originalM != meters
}

/** One live stop and its armed alarms. The position is used for the straight-line check and the map circles only (Law 8). */
data class EditableStop(val id: String, val name: String, val lat: Double, val lon: Double, val alarms: List<EditableAlarm>) {
    override fun toString(): String = "EditableStop(id=$id, alarms=${alarms.size})"
}

/**
 * When the trip changes under an open "Edit alarms" sheet (an alarm rang, a stop was added), the sheet reloads
 * from the trip and keeps what the user typed for alarms that are still armed (DIV-025 item 5).
 */
object EditCarry {
    /** The armed alarm ids of [stops]: what the sheet's state is keyed on. */
    fun armedIds(stops: List<EditableStop>): List<String> = stops.flatMap { s -> s.alarms.map { it.id } }

    /**
     * Each stop's drafts for the reloaded [stops]: a still-armed alarm keeps the distance the user set, an alarm the
     * user added here and the trip does not hold stays, and an alarm the trip no longer holds is gone.
     */
    fun drafts(stops: List<EditableStop>, old: Map<String, List<EditableAlarm>>): Map<String, List<EditableAlarm>> =
        stops.associate { s ->
            val before = old[s.id] ?: return@associate s.id to s.alarms
            val held = s.alarms.map { a -> before.firstOrNull { it.id == a.id }?.let { a.copy(meters = it.meters) } ?: a }
            val added = before.filter { b -> b.originalM == null && s.alarms.none { it.id == b.id } }
            s.id to (held + added)
        }
}

/** A stop's whole armed-alarm list to send to the trip; the three lists line up. */
data class StopAlarmEdit(val stopId: String, val alarmIds: List<String>, val radiiM: List<Double>, val triggerModes: List<AlarmTriggerMode>)

/** R4 for one changed or added alarm: the user is already inside its new distance. */
internal data class InsideChange(val stopId: String, val stopName: String, val alarmId: String, val meters: Double, val distanceM: Double)

/**
 * The edit state of "Edit alarms" (UX-15; FEAT-ARRIVAL-ALARM §3): every stop keeps 1 to 3 alarms,
 * so an edit can never leave a stop unarmed, and a change is only sent whole by [edits].
 */
internal object AlarmEditRules {
    fun valid(stops: List<EditableStop>, drafts: Map<String, List<EditableAlarm>>): Boolean =
        stops.all { s ->
            val a = drafts[s.id].orEmpty()
            a.size in 1..StopRules.MAX_ALARMS && a.all { RadiusPolicy.isValid(it.meters) }
        }

    fun dirty(stops: List<EditableStop>, drafts: Map<String, List<EditableAlarm>>): Boolean =
        stops.any { s -> drafts[s.id].orEmpty() != s.alarms }

    /** The alarms the user is already inside, among those added or given a new distance (R4). */
    fun inside(stops: List<EditableStop>, drafts: Map<String, List<EditableAlarm>>, distanceToM: (Double, Double) -> Double?): List<InsideChange> =
        stops.flatMap { s ->
            val d = distanceToM(s.lat, s.lon) ?: return@flatMap emptyList()
            drafts[s.id].orEmpty().filter { it.changed && d <= it.meters }.map { InsideChange(s.id, s.name, it.id, it.meters, d) }
        }

    /** The smallest distance among the changed alarms, or among all when none changed: what pre-flight checks. */
    fun smallest(drafts: Map<String, List<EditableAlarm>>): Double? {
        val all = drafts.values.flatten()
        return (all.filter { it.changed }.ifEmpty { all }).minOfOrNull { it.meters }
    }

    /** The edits to send: one per stop that changed, with "Arm anyway" applied to the alarms in [pending]. */
    fun edits(stops: List<EditableStop>, drafts: Map<String, List<EditableAlarm>>, pending: Set<String>): List<StopAlarmEdit> =
        stops.filter { s -> drafts[s.id].orEmpty() != s.alarms }.map { s ->
            val a = drafts[s.id].orEmpty()
            StopAlarmEdit(
                s.id,
                a.map { it.id },
                a.map { it.meters },
                a.map { if (it.id in pending) AlarmTriggerMode.PENDING_ARRIVAL else AlarmTriggerMode.RADIUS },
            )
        }
}

/** What the open "Edit alarms" sheet holds: each stop's alarms as edited, pre-flight, and the questions asked on Save. */
@Stable
internal class EditAlarmsState(
    val stops: List<EditableStop>,
    private val contextOf: () -> PlanContext,
    carried: Map<String, List<EditableAlarm>>? = null,
) {
    var drafts by mutableStateOf(if (carried == null) stops.associate { it.id to it.alarms } else EditCarry.drafts(stops, carried))
        private set
    val gate = PreflightGate()
    var asking by mutableStateOf<List<InsideChange>?>(null)
    var distanceFor by mutableStateOf<Pair<String, String>?>(null)

    val canSave: Boolean get() = AlarmEditRules.valid(stops, drafts) && AlarmEditRules.dirty(stops, drafts)

    fun alarmsOf(stopId: String): List<EditableAlarm> = drafts[stopId].orEmpty()

    fun change(stopId: String, alarms: List<EditableAlarm>) {
        drafts = drafts + (stopId to alarms)
        gate.reset()
    }

    /** Save: pre-flight first, then the R4 question for any alarm already inside; else [onSave] at once. */
    fun press(onSave: (List<StopAlarmEdit>) -> Unit) {
        val smallest = AlarmEditRules.smallest(drafts) ?: return
        val context = contextOf()
        if (!gate.pass(Preflight.check(context.preflight(smallest)))) return
        val inside = AlarmEditRules.inside(stops, drafts, context.distanceToM)
        if (inside.isEmpty()) onSave(AlarmEditRules.edits(stops, drafts, emptySet())) else asking = inside
    }

    fun saveAnyway(inside: List<InsideChange>, onSave: (List<StopAlarmEdit>) -> Unit) {
        asking = null
        onSave(AlarmEditRules.edits(stops, drafts, inside.map { it.alarmId }.toSet()))
    }
}

/**
 * "Edit alarms" for a running trip (UX-15; FEAT-ARRIVAL-ALARM §3): change a distance, remove an
 * alarm, or add one, per stop. The last alarm of a stop can't be removed (end the trip instead),
 * so the trip is never left unarmed. Save reruns pre-flight (R26) and the R4 question for any
 * alarm the user is already inside; the other alarms stay armed throughout. The new distances
 * show on the map while this is open (UX-19). Every control is labelled and at least 48 dp.
 */
@Composable
fun EditAlarmsSheet(
    stops: List<EditableStop>,
    context: PlanContext,
    mode: TravelMode,
    onSave: (List<StopAlarmEdit>) -> Unit,
    onFix: (PreflightItem) -> Unit,
    onBack: () -> Unit,
) {
    val latest by rememberUpdatedState(context)
    // Keyed on the armed ids: a trip that changes underneath reloads the sheet and says so (DIV-025 item 5).
    val armed = EditCarry.armedIds(stops)
    var previous by remember { mutableStateOf<EditAlarmsState?>(null) }
    var changedNotice by remember { mutableStateOf(false) }
    val state = remember(armed) { EditAlarmsState(stops, { latest }, previous?.drafts) }
    LaunchedEffect(state) {
        if (previous != null && previous !== state) changedNotice = true
        previous = state
    }
    ReportRadii("edit", stops.map { PreviewRing(it.lat, it.lon, state.alarmsOf(it.id).map { a -> a.meters }) })
    Column(Modifier.fillMaxWidth().fillMaxHeight()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(KairosIcons.ArrowBack, contentDescription = "Back without saving") }
                Spacer(Modifier.width(8.dp))
                Text("Edit alarms", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
            }
            if (changedNotice) {
                Text(
                    "This trip changed. Check the alarms and save again.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            stops.forEachIndexed { i, stop -> StopAlarms(state, stop, stop.name.ifBlank { PlanRules.defaultName(i + 1) }, titled = stops.size > 1) }
            if (state.gate.findings.isNotEmpty()) {
                SectionHeading("Before you save")
                val f = state.gate.findings
                val shown = if (f.any { it.item == PreflightItem.LOCATION_PERMISSION }) f.filterNot { it.item == PreflightItem.DISCLOSURE } else f
                shown.forEach { finding -> FindingItem(finding, onFix = { onFix(finding.item) }) }
            }
        }
        val label = if (state.gate.anyway) "Save anyway" else "Save alarms"
        StickyAction(label = label, description = "$label for this trip", enabled = state.canSave) { state.press(onSave) }
    }
    state.asking?.let { inside -> InsideAlarmsDialog(inside, mode, onChange = { state.asking = null }, onSaveAnyway = { state.saveAnyway(inside, onSave) }) }
    state.distanceFor?.let { (stopId, alarmId) ->
        val alarms = state.alarmsOf(stopId)
        val index = alarms.indexOfFirst { it.id == alarmId }
        if (index < 0) {
            state.distanceFor = null
        } else {
            DistanceDialog(index = index, initialM = alarms[index].meters, onDismiss = { state.distanceFor = null }, onConfirm = { m ->
                state.change(stopId, alarms.map { if (it.id == alarmId) it.copy(meters = m) else it })
                state.distanceFor = null
            })
        }
    }
}

/** One stop's alarm rows, the note when it is down to one, and "Add another alarm". */
@Composable
private fun StopAlarms(state: EditAlarmsState, stop: EditableStop, name: String, titled: Boolean) {
    val alarms = state.alarmsOf(stop.id)
    if (titled) SectionHeading(name)
    alarms.forEachIndexed { j, alarm ->
        EditAlarmRow(
            number = j + 1,
            alarm = alarm,
            stopName = name,
            removable = PlanRules.canRemoveAlarm(alarms.size),
            onChange = { state.distanceFor = stop.id to alarm.id },
            onRemove = { state.change(stop.id, alarms.filter { it.id != alarm.id }) },
        )
    }
    if (!PlanRules.canRemoveAlarm(alarms.size)) CapNote("A stop keeps at least one alarm. To stop alarms for it, end the trip or mark it done.")
    AddAlarmButton(alarms.size) {
        state.change(stop.id, alarms + EditableAlarm(UUID.randomUUID().toString(), nextAlarmRadius(alarms.map { it.meters }), null))
    }
}

/** R4 for Edit alarms: the user is already inside a changed or added distance (FEAT-ARRIVAL-ALARM §3). */
@Composable
private fun InsideAlarmsDialog(inside: List<InsideChange>, mode: TravelMode, onChange: () -> Unit, onSaveAnyway: () -> Unit) {
    val first = inside.maxBy { it.meters }
    AlertDialog(
        onDismissRequest = onChange,
        title = { Text("You're already within ${DistanceFormat.radius(first.meters)} of ${first.stopName}") },
        text = {
            Text(
                "Change the distance, or save anyway. It will then ring when you're about " +
                    "${DistanceFormat.radius(ArrivalPolicy.forRadii(mode, inside.map { it.meters }))} away.",
            )
        },
        confirmButton = { TextButton(onClick = onSaveAnyway, modifier = Modifier.heightIn(min = 48.dp)) { Text("Save anyway") } },
        dismissButton = { TextButton(onClick = onChange, modifier = Modifier.heightIn(min = 48.dp)) { Text("Change distance") } },
    )
}

@Composable
private fun EditAlarmRow(number: Int, alarm: EditableAlarm, stopName: String, removable: Boolean, onChange: () -> Unit, onRemove: () -> Unit) {
    val valid = RadiusPolicy.isValid(alarm.meters)
    val distance = DistanceFormat.radius(alarm.meters)
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Alarm $number", style = MaterialTheme.typography.labelLarge)
                Text(
                    if (valid) "Rings within $distance" else "Distance must be between 0.2 and 50 km",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (valid) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                )
            }
            OutlinedButton(
                onClick = onChange,
                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Change distance for alarm $number at $stopName, now $distance" },
            ) { Text("Change") }
            IconButton(onClick = onRemove, enabled = removable, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(KairosIcons.Delete, contentDescription = "Remove alarm $number at $stopName")
            }
        }
    }
}
