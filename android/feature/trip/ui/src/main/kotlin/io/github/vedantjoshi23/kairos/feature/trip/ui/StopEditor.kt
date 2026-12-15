package io.github.vedantjoshi23.kairos.feature.trip.ui

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import io.github.vedantjoshi23.kairos.core.designsystem.KairosIcons
import io.github.vedantjoshi23.kairos.feature.trip.domain.BundledTone
import io.github.vedantjoshi23.kairos.feature.trip.domain.DistanceFormat
import io.github.vedantjoshi23.kairos.feature.trip.domain.PlanRules
import io.github.vedantjoshi23.kairos.feature.trip.domain.RadiusPolicy
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopRules
import io.github.vedantjoshi23.kairos.feature.trip.domain.ToneRef
import java.util.UUID

/**
 * The stop editor (FEAT-ERRAND-TRIP §3, "Stop fields"; slice E3): a name (1-60, blank means
 * "Stop N"), a note (≤500), a checklist (≤30 items of ≤80) and 1-3 alarms, each with the arm
 * form's distance slider and the E1 name, sound and vibration editor. During a trip the
 * alarms of an existing stop are shown, not edited ([alarmsEditable] false). [footer] sits at
 * the end of the scrolling body (pre-flight results). The save bar stays put; every control
 * is labelled and ≥48 dp, and the body scrolls at 200% font (Law 14).
 */
@Composable
fun StopEditor(
    number: Int,
    initial: StopDraft,
    context: PlanContext,
    saveLabel: String,
    onSave: (StopDraft) -> Unit,
    onCancel: () -> Unit,
    alarmsEditable: Boolean = true,
    footer: @Composable () -> Unit = {},
) {
    var draft by remember { mutableStateOf(initial) }
    // During a trip an existing stop's alarms are shown, not edited, so only the text is checked.
    val valid = !alarmsEditable || draft.alarms.size in StopRules.MIN_ALARMS..StopRules.MAX_ALARMS && draft.alarms.all { RadiusPolicy.isValid(it.meters) }
    // UX-19: the stop's circles show on the map while the editor is open, as for the arm form.
    ReportRadii("stop", listOf(PreviewRing(draft.lat, draft.lon, draft.alarms.map { it.meters })))
    Column(Modifier.fillMaxWidth().fillMaxHeight()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCancel) { Icon(KairosIcons.ArrowBack, contentDescription = "Back without saving") }
                Spacer(Modifier.width(8.dp))
                Text("Stop $number", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
            }
            StopTextFields(draft, number) { draft = it }
            SectionHeading("Checklist")
            ChecklistEditor(draft.items) { draft = draft.copy(items = it) }
            SectionHeading("Alarms")
            if (alarmsEditable) {
                AlarmsEditor(draft.alarms, context) { draft = draft.copy(alarms = it) }
            } else if (draft.alarms.isEmpty()) {
                Text("Every alarm here has rung.", style = MaterialTheme.typography.bodyMedium)
            } else {
                draft.alarms.forEach { a -> Text("Rings within ${DistanceFormat.radius(a.meters)}", style = MaterialTheme.typography.bodyMedium) }
            }
            footer()
        }
        StickyAction(label = saveLabel, description = "$saveLabel: ${draft.displayName(number)}", enabled = valid) {
            onSave(draft.copy(name = draft.name.trim(), note = draft.note.trim(), items = draft.items.filter { it.text.isNotBlank() }))
        }
    }
}

@Composable
internal fun SectionHeading(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp).semantics { heading() })
}

@Composable
private fun StopTextFields(draft: StopDraft, number: Int, onChange: (StopDraft) -> Unit) {
    OutlinedTextField(
        value = draft.name,
        onValueChange = { onChange(draft.copy(name = it.take(StopRules.NAME_MAX))) },
        label = { Text("Stop name") },
        placeholder = { Text(PlanRules.defaultName(number)) },
        supportingText = { Text("${draft.name.length}/${StopRules.NAME_MAX}") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = draft.note,
        onValueChange = { onChange(draft.copy(note = it.take(StopRules.NOTE_MAX))) },
        label = { Text("Note (optional)") },
        supportingText = { Text("${draft.note.length}/${StopRules.NOTE_MAX}") },
        minLines = 2,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * The checklist editor: items in user order, each a labelled text field ("Item 1") with its
 * own remove button; "Add item" is disabled at 30 with the reason (FEAT-ERRAND-TRIP §3).
 * Blank items are dropped on save.
 */
@Composable
internal fun ChecklistEditor(items: List<ItemDraft>, onChange: (List<ItemDraft>) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEachIndexed { i, item ->
            key(item.id) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = item.text,
                        onValueChange = { t -> onChange(items.map { if (it.id == item.id) it.copy(text = t.take(StopRules.ITEM_MAX)) else it }) },
                        label = { Text("Item ${i + 1}") },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { onChange(items.filter { it.id != item.id }) }) {
                        Icon(KairosIcons.Delete, contentDescription = "Remove item ${i + 1}")
                    }
                }
            }
        }
        val canAdd = PlanRules.canAddItem(items.size)
        OutlinedButton(onClick = { onChange(items + ItemDraft(UUID.randomUUID().toString(), "")) }, enabled = canAdd, modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(KairosIcons.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Add item")
        }
        if (!canAdd) CapNote(PlanRules.ITEMS_CAP_TEXT)
    }
}

/**
 * A stop's 1-3 alarms with the arm form's cards: the distance slider, a typed distance, and
 * the E1 name, sound and vibration editor (FEAT-ALARM-CUSTOMISATION §3). The last alarm can't
 * be removed; a fourth can't be added (DIV-008).
 */
@Composable
internal fun AlarmsEditor(alarms: List<AlarmDraft>, context: PlanContext, onChange: (List<AlarmDraft>) -> Unit) {
    var editing by remember { mutableStateOf<Int?>(null) }
    var customising by remember { mutableStateOf<Int?>(null) }
    fun replace(i: Int, a: AlarmDraft) = onChange(alarms.mapIndexed { j, old -> if (j == i) a else old })
    alarms.forEachIndexed { i, draft ->
        key(draft.id) {
            AlarmCard(
                index = i,
                meters = draft.meters,
                content = draft.content,
                toneLabel = context.tones?.label(draft.content.tone ?: context.alarmDefaults.tone)
                    ?: (draft.content.tone as? ToneRef.Bundled)?.tone?.label ?: BundledTone.FALLBACK.label,
                vibrationLabel = (draft.content.vibration ?: context.alarmDefaults.vibration).label,
                removable = PlanRules.canRemoveAlarm(alarms.size),
                onChange = { m -> replace(i, draft.copy(meters = m)) },
                onEdit = { editing = i },
                onCustomise = { customising = i },
                onRemove = { onChange(alarms.filterIndexed { j, _ -> j != i }) },
            )
        }
    }
    AddAlarmButton(alarms.size) { onChange(alarms + AlarmDraft((alarms.maxOfOrNull { it.id } ?: -1) + 1, nextAlarmRadius(alarms.map { it.meters }))) }
    editing?.let { i ->
        val current = alarms.getOrNull(i)
        if (current == null) {
            editing = null
        } else {
            DistanceDialog(index = i, initialM = current.meters, onDismiss = { editing = null }, onConfirm = { m ->
                replace(i, current.copy(meters = m))
                editing = null
            })
        }
    }
    customising?.let { i ->
        val current = alarms.getOrNull(i)
        if (current == null) {
            customising = null
        } else {
            AlarmDetailsDialog(
                alarmNumber = i + 1,
                radiusM = current.meters,
                initial = current.content,
                defaultTone = context.alarmDefaults.tone,
                defaultVibration = context.alarmDefaults.vibration,
                services = context.tones,
                onDismiss = { customising = null },
                onConfirm = { content ->
                    replace(i, current.copy(content = content))
                    customising = null
                },
            )
        }
    }
}
