package io.github.vedantjoshi23.kairos.feature.trip.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.vedantjoshi23.kairos.core.designsystem.KairosIcons
import io.github.vedantjoshi23.kairos.feature.trip.domain.ModeHints
import io.github.vedantjoshi23.kairos.feature.trip.domain.PlanRules
import io.github.vedantjoshi23.kairos.feature.trip.domain.PreflightItem
import io.github.vedantjoshi23.kairos.feature.trip.domain.RadiusPolicy
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopPlan
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import kotlin.math.abs

/**
 * The errand plan sheet (FEAT-ERRAND-TRIP §3; slice E3): the travel mode for the whole trip
 * (R22), the stops in the order of visit with their numbers, alarms and items, reordered by
 * drag or by Move up and Move down (the TalkBack path), edited and removed; "Add a stop"
 * (disabled at 10 with the reason); "Suggest order" and the straight-line path (slice E5,
 * [PathPanel]); and Start, which runs pre-flight (R26) and the R4 dialog
 * per stop before [onStart] gets the stops to arm (ADR-0011 point 2). Looks per UX-BRIEF §3.5.
 */
@Composable
fun PlanSheet(
    stops: List<StopDraft>,
    context: PlanContext,
    initialMode: TravelMode?,
    onModeChange: (TravelMode) -> Unit,
    onEdit: (index: Int) -> Unit,
    onMove: (from: Int, to: Int) -> Unit,
    onRemove: (index: Int) -> Unit,
    onAddStop: () -> Unit,
    onStart: (TravelMode, List<StopPlan>) -> Unit,
    onFix: (PreflightItem) -> Unit,
    onBack: () -> Unit,
    path: PathView? = null,
    orderLabel: String? = null,
    onSuggestOrder: (() -> Unit)? = null,
) {
    var mode by remember { mutableStateOf(initialMode) }
    val latest by rememberUpdatedState(context)
    val flow = remember { ArmFlow { latest } }
    val valid = mode != null && stops.isNotEmpty() && stops.all { s -> s.alarms.isNotEmpty() && s.alarms.all { RadiusPolicy.isValid(it.meters) } }
    Column(Modifier.fillMaxWidth().fillMaxHeight()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(KairosIcons.ArrowBack, contentDescription = "Back to map") }
                Spacer(Modifier.width(8.dp))
                Text("Errand plan", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
            }
            SectionHeading("How are you travelling?")
            ModePicker(mode = mode, onSelect = {
                mode = it
                onModeChange(it)
            })
            mode?.let { Text(ModeHints.arrival(it, stops.flatMap { s -> s.alarms.map { a -> a.meters } }), style = MaterialTheme.typography.bodySmall) }
            SectionHeading("Stops")
            stops.forEachIndexed { i, stop ->
                key(stop.id) {
                    PlanStopRow(i, stop, stops.size, onEdit = { onEdit(i) }, onMove = onMove, onRemove = { onRemove(i) })
                }
            }
            val canAdd = PlanRules.canAddStop(stops.size)
            OutlinedButton(onClick = onAddStop, enabled = canAdd, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(KairosIcons.AlarmAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Add a stop")
            }
            Text(if (canAdd) "Long-press the map where the next stop is." else PlanRules.STOPS_CAP_TEXT, style = MaterialTheme.typography.bodySmall)
            onSuggestOrder?.let { PathPanel(path, orderLabel, canSuggest = stops.size >= 2, onSuggestOrder = it) }
            if (flow.gate.findings.isNotEmpty()) {
                SectionHeading("Before you go")
                val f = flow.gate.findings
                val shown = if (f.any { it.item == PreflightItem.LOCATION_PERMISSION }) f.filterNot { it.item == PreflightItem.DISCLOSURE } else f
                shown.forEach { finding -> FindingItem(finding, onFix = { onFix(finding.item) }) }
            }
        }
        val label = if (flow.gate.anyway) "Start anyway" else "Start trip"
        StickyAction(label = label, description = "$label with ${stops.size} ${if (stops.size == 1) "stop" else "stops"}", enabled = valid) {
            val chosen = mode
            if (chosen != null) flow.press(stops, chosen) { plans -> onStart(chosen, plans) }
        }
    }
    InsideDialog(flow)
}

/**
 * One stop of the plan: its number (the map marker's), name and what it holds, then Move up,
 * Move down, Edit and Remove, each a labelled ≥48 dp button naming the stop. The handle on
 * the left reorders by drag; it is hidden from TalkBack, which uses Move up and Move down.
 */
@Composable
private fun PlanStopRow(index: Int, stop: StopDraft, count: Int, onEdit: () -> Unit, onMove: (Int, Int) -> Unit, onRemove: () -> Unit) {
    val number = index + 1
    val name = stop.displayName(number)
    val items = stop.items.count { it.text.isNotBlank() }
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 4.dp, end = 8.dp, top = 8.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DragHandle(index, count, onMove)
                StopNumber(number)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${stop.alarms.size} ${if (stop.alarms.size == 1) "alarm" else "alarms"} · $items ${if (items == 1) "item" else "items"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (index > 0) {
                    IconButton(onClick = { onMove(index, index - 1) }) { Icon(KairosIcons.ExpandMore, contentDescription = "Move $name up", modifier = Modifier.rotate(180f)) }
                }
                if (index < count - 1) {
                    IconButton(onClick = { onMove(index, index + 1) }) { Icon(KairosIcons.ExpandMore, contentDescription = "Move $name down") }
                }
                IconButton(onClick = onEdit) { Icon(KairosIcons.Edit, contentDescription = "Edit $name") }
                IconButton(onClick = onRemove) { Icon(KairosIcons.Delete, contentDescription = "Remove $name") }
            }
        }
    }
}

/** Drag to reorder: every 48 dp of travel moves the stop one place (FEAT-ERRAND-TRIP §3, "by drag"). */
@Composable
private fun DragHandle(index: Int, count: Int, onMove: (Int, Int) -> Unit) {
    val step = with(LocalDensity.current) { 48.dp.toPx() }
    val at by rememberUpdatedState(index)
    val size by rememberUpdatedState(count)
    val move by rememberUpdatedState(onMove)
    var travel by remember { mutableFloatStateOf(0f) }
    val dots = MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        Modifier
            .size(48.dp)
            .clearAndSetSemantics {}
            .pointerInput(Unit) {
                detectVerticalDragGestures(onDragEnd = { travel = 0f }, onDragCancel = { travel = 0f }) { change, dy ->
                    change.consume()
                    travel += dy
                    val to = at + if (travel > 0) 1 else -1
                    if (abs(travel) >= step && to in 0 until size) {
                        move(at, to)
                        travel -= if (travel > 0) step else -step
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(width = 12.dp, height = 20.dp)) {
            for (row in 0..2) {
                for (col in 0..1) drawCircle(dots, radius = 2.dp.toPx(), center = Offset(col * 8.dp.toPx() + 2.dp.toPx(), row * 8.dp.toPx() + 2.dp.toPx()))
            }
        }
    }
}
