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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.vedantjoshi23.kairos.core.designsystem.KairosIcons
import io.github.vedantjoshi23.kairos.core.designsystem.tabular
import io.github.vedantjoshi23.kairos.feature.trip.domain.ChecklistItem
import io.github.vedantjoshi23.kairos.feature.trip.domain.DistanceFormat
import io.github.vedantjoshi23.kairos.feature.trip.domain.ErrandText
import io.github.vedantjoshi23.kairos.feature.trip.domain.PlanRules
import io.github.vedantjoshi23.kairos.feature.trip.domain.PreflightItem
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopPlan
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopPrompt
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopState
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode

/**
 * The errand part of the trip card (FEAT-ERRAND-TRIP §3): "Next stop" with its straight-line
 * distance, then each stop with its state and ticked items, and the way into the stop list.
 */
@Composable
fun ErrandTripSummary(stops: List<TripStopView>, onOpenStops: () -> Unit) {
    val next = stops.firstOrNull { it.isNext }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(ErrandText.summary(stops.size), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (next != null) {
            Text("Next stop: ${next.name}", style = MaterialTheme.typography.titleMedium)
            Text(
                next.distanceM?.let { "${DistanceFormat.remaining(it)} in a straight line" } ?: "Waiting for location…",
                style = MaterialTheme.typography.bodyMedium.tabular,
            )
        }
        stops.forEachIndexed { i, s ->
            val ticked = ErrandText.ticked(s.items.count { it.checked }, s.items.size)
            Text(
                "${i + 1}. ${s.name} · ${ErrandText.state(s.state)} · $ticked",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        FilledTonalButton(onClick = onOpenStops, modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(KairosIcons.Edit, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Stops and checklists")
        }
    }
}

/** What a stop action is waiting to confirm. */
private data class Pending(val stop: TripStopView, val remove: Boolean)

/**
 * The stops of a running trip (FEAT-ERRAND-TRIP §3): tick items, Done here, edit, reorder by
 * Move up and Move down, remove, and add a stop by long-press. Remove and Done here ask first
 * while the stop has an active alarm; removing the last such stop uses the "End trip" dialog,
 * because it ends the trip (R2). Every control is labelled and ≥48 dp (Law 14).
 */
@Composable
fun TripStopsSheet(
    stops: List<TripStopView>,
    onTick: (stopId: String, itemId: String, checked: Boolean) -> Unit,
    onMove: (from: Int, to: Int) -> Unit,
    onEdit: (stopId: String) -> Unit,
    onDone: (stopId: String) -> Unit,
    onRemove: (stopId: String) -> Unit,
    onBack: () -> Unit,
    path: PathView? = null,
    orderLabel: String? = null,
    onSuggestOrder: (() -> Unit)? = null,
) {
    var pending by remember { mutableStateOf<Pending?>(null) }
    Column(
        Modifier.fillMaxWidth().fillMaxHeight().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(KairosIcons.ArrowBack, contentDescription = "Back to trip") }
            Spacer(Modifier.width(8.dp))
            Text(ErrandText.summary(stops.size), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
        }
        Text("Long-press the map to add a stop.", style = MaterialTheme.typography.bodySmall)
        stops.forEachIndexed { i, s ->
            TripStopCard(
                index = i,
                stop = s,
                count = stops.size,
                onTick = { item, checked -> onTick(s.id, item, checked) },
                onMove = onMove,
                onEdit = { onEdit(s.id) },
                onDone = { if (s.prompt == StopPrompt.NONE) onDone(s.id) else pending = Pending(s, remove = false) },
                onRemove = { if (s.prompt == StopPrompt.NONE) onRemove(s.id) else pending = Pending(s, remove = true) },
            )
        }
        // Reaching a stop out of order never reorders: "Suggest order" is offered again (FEAT-ERRAND-TRIP §7).
        onSuggestOrder?.let { PathPanel(path, orderLabel, canSuggest = stops.count { it.state != StopState.DONE } >= 2, onSuggestOrder = it) }
    }
    pending?.let { p ->
        ConfirmStopDialog(p, onDismiss = { pending = null }) {
            pending = null
            if (p.remove) onRemove(p.stop.id) else onDone(p.stop.id)
        }
    }
}

@Composable
private fun TripStopCard(
    index: Int,
    stop: TripStopView,
    count: Int,
    onTick: (itemId: String, checked: Boolean) -> Unit,
    onMove: (Int, Int) -> Unit,
    onEdit: () -> Unit,
    onDone: () -> Unit,
    onRemove: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            // A done stop keeps its place and number, dimmed with a check mark (DIV-010 ruling).
            val done = stop.state == StopState.DONE
            val header = if (done) Modifier.alpha(DONE_ALPHA).clearAndSetSemantics { contentDescription = "Stop ${index + 1}, ${stop.name}, done" } else Modifier
            Row(header, verticalAlignment = Alignment.CenterVertically) {
                if (done) DoneMark() else StopNumber(index + 1)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(stop.name, style = MaterialTheme.typography.titleMedium)
                    val where = stop.distanceM?.let { " · ${DistanceFormat.remaining(it)}" }.orEmpty()
                    Text("${ErrandText.state(stop.state)}$where", style = MaterialTheme.typography.bodySmall.tabular)
                }
            }
            stop.note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            stop.items.forEach { item -> ItemCheckRow(item) { onTick(item.id.value, it) } }
            if (stop.items.isNotEmpty() && stop.items.all { it.checked } && stop.state != StopState.DONE) {
                // Ticking the last item offers "Done here"; it never applies it (FEAT-ERRAND-TRIP §3).
                Text("Everything here is ticked.", style = MaterialTheme.typography.bodyMedium)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                if (stop.state != StopState.DONE) {
                    TextButton(onClick = onDone, modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Done at ${stop.name}" }) { Text("Done here") }
                }
                if (index > 0) {
                    IconButton(onClick = { onMove(index, index - 1) }) { Icon(KairosIcons.ExpandMore, contentDescription = "Move ${stop.name} up", modifier = Modifier.rotate(180f)) }
                }
                if (index < count - 1) {
                    IconButton(onClick = { onMove(index, index + 1) }) { Icon(KairosIcons.ExpandMore, contentDescription = "Move ${stop.name} down") }
                }
                IconButton(onClick = onEdit) { Icon(KairosIcons.Edit, contentDescription = "Edit ${stop.name}") }
                IconButton(onClick = onRemove) { Icon(KairosIcons.Delete, contentDescription = "Remove ${stop.name}") }
            }
        }
    }
}

/** A checklist item as a checkbox: role, state and the label "x, not got" (FEAT-ERRAND-TRIP §3, TalkBack). */
@Composable
internal fun ItemCheckRow(item: ChecklistItem, onChecked: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = item.checked, role = Role.Checkbox, onValueChange = onChecked)
            .semantics { contentDescription = ErrandText.item(item.text, item.checked) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = item.checked, onCheckedChange = null)
        Spacer(Modifier.width(8.dp))
        Text(item.text, style = MaterialTheme.typography.bodyLarge)
    }
}

/**
 * The stop confirmations (FEAT-ERRAND-TRIP §3): "Remove <name>? Its alarms will be turned
 * off."; removing the last stop with an active alarm uses the "End trip" dialog; "Done here"
 * with an alarm still active asks, and says when it ends the trip.
 */
@Composable
private fun ConfirmStopDialog(p: Pending, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val endsTrip = p.stop.prompt == StopPrompt.END_TRIP
    val words = when {
        p.remove && endsTrip -> listOf("End this trip?", "Your armed alarms will be turned off.", "End trip", "Keep trip")
        p.remove -> listOf(ErrandText.removeTitle(p.stop.name), ErrandText.REMOVE_TEXT, "Remove", "Keep stop")
        else -> listOf(ErrandText.doneTitle(p.stop.name), ErrandText.doneText(endsTrip), "Done here", "Not yet")
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(words[0]) },
        text = { Text(words[1]) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(words[2]) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(words[3]) } },
    )
}

/**
 * Adding a stop during a trip (FEAT-ERRAND-TRIP §3): the stop editor, then pre-flight (R26)
 * and the R4 dialog for the new stop's alarms before [onAdd] arms it under the trip's [mode].
 */
@Composable
fun AddStopSheet(
    number: Int,
    initial: StopDraft,
    context: PlanContext,
    mode: TravelMode,
    onAdd: (StopPlan) -> Unit,
    onFix: (PreflightItem) -> Unit,
    onCancel: () -> Unit,
) {
    val latest by rememberUpdatedState(context)
    val flow = remember { ArmFlow { latest } }
    StopEditor(
        number = number,
        initial = initial,
        context = context,
        saveLabel = if (flow.gate.anyway) "Add anyway" else "Add stop",
        onSave = { draft -> flow.press(listOf(draft), mode) { plans -> onAdd(plans.single()) } },
        onCancel = onCancel,
        footer = {
            if (flow.gate.findings.isNotEmpty()) {
                SectionHeading("Before you go")
                flow.gate.findings.forEach { f -> FindingItem(f, onFix = { onFix(f.item) }) }
            }
        },
    )
    InsideDialog(flow)
}

/** "Add stop here?": a long-press during a trip asks before it opens the editor (FEAT-ERRAND-TRIP §3). */
@Composable
fun AddStopHereDialog(canAdd: Boolean, onAdd: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (canAdd) "Add stop here?" else "Can't add a stop") },
        text = { Text(if (canAdd) "It joins this trip with its own alarm." else PlanRules.STOPS_CAP_TEXT) },
        confirmButton = {
            if (canAdd) TextButton(onClick = onAdd) { Text("Add stop") } else TextButton(onClick = onDismiss) { Text("OK") }
        },
        dismissButton = { if (canAdd) TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** The plan's place in the bottom slot while the user drops the next pin (FEAT-ERRAND-TRIP §3). */
@Composable
fun PlanSlotCard(count: Int, onOpen: () -> Unit, onDiscard: () -> Unit) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(ErrandText.summary(count), style = MaterialTheme.typography.titleMedium)
        Text("Long-press the map where the next stop is.", style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = onOpen, modifier = Modifier.heightIn(min = 48.dp)) { Text("Open plan") }
            OutlinedButton(onClick = onDiscard, modifier = Modifier.heightIn(min = 48.dp)) { Text("Discard plan") }
        }
    }
}
