package io.github.vedantjoshi23.kairos.feature.trip.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmContent
import io.github.vedantjoshi23.kairos.feature.trip.domain.BundledTone
import io.github.vedantjoshi23.kairos.feature.trip.domain.ToneRef
import io.github.vedantjoshi23.kairos.feature.trip.domain.VibrationPatternId

/**
 * What the alarm customisation UI needs from the platform, supplied by app/ (the composition
 * root): tone labels, the pre-flight tone check, the system alarm-tone picker and previews
 * (FEAT-ALARM-CUSTOMISATION §3). The picker never offers a silent tone.
 */
interface AlarmToneServices {
    fun label(tone: ToneRef?): String
    fun canPlay(tone: ToneRef): Boolean
    fun pickSystemTone(current: ToneRef?, onPicked: (ToneRef) -> Unit)
    fun previewTone(tone: ToneRef?)
    fun previewVibration(pattern: VibrationPatternId)
    fun stopPreview()
}

/** One alarm's editable content in the arm form; null tone or vibration means "the app default". */
data class AlarmContentDraft(
    val name: String = "",
    val description: String = "",
    val tone: ToneRef? = null,
    val vibration: VibrationPatternId? = null,
) {
    fun toContent(defaultVibration: VibrationPatternId): AlarmContent =
        AlarmContent.of(name, description, tone, vibration ?: defaultVibration)

    /** The name shown and announced: the user's, or "<radius> alarm". */
    fun displayName(radiusM: Double): String = name.trim().ifBlank { AlarmContent.defaultName(radiusM) }
}

/**
 * The per-alarm editor: name (≤40), description (≤140), sound and vibration. There is no
 * silent sound and no "off" vibration (R28; Law 14). Every option is a labelled ≥48 dp row,
 * and the body scrolls at 200% font (STD-ACCESSIBILITY rules 1-2).
 */
@Composable
fun AlarmDetailsDialog(
    alarmNumber: Int,
    radiusM: Double,
    initial: AlarmContentDraft,
    defaultTone: ToneRef?,
    defaultVibration: VibrationPatternId,
    services: AlarmToneServices?,
    onDismiss: () -> Unit,
    onConfirm: (AlarmContentDraft) -> Unit,
) {
    var draft by remember { mutableStateOf(initial) }
    DisposableEffect(Unit) { onDispose { services?.stopPreview() } }
    val scroll = rememberScrollState()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Alarm $alarmNumber") },
        text = {
            Column(Modifier.scrollHint(scroll, AlertDialogDefaults.containerColor).verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = draft.name,
                    onValueChange = { draft = draft.copy(name = it.take(AlarmContent.NAME_MAX)) },
                    label = { Text("Name") },
                    placeholder = { Text(AlarmContent.defaultName(radiusM)) },
                    supportingText = { Text("${draft.name.length}/${AlarmContent.NAME_MAX}") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = draft.description,
                    onValueChange = { draft = draft.copy(description = it.take(AlarmContent.DESCRIPTION_MAX)) },
                    label = { Text("Description (optional)") },
                    supportingText = { Text("${draft.description.length}/${AlarmContent.DESCRIPTION_MAX}") },
                    minLines = 2,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ToneChoices(
                    selected = draft.tone,
                    defaultLabel = services?.label(defaultTone) ?: BundledTone.FALLBACK.label,
                    services = services,
                    onSelect = { draft = draft.copy(tone = it) },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                VibrationChoices(
                    selected = draft.vibration ?: defaultVibration,
                    services = services,
                    onSelect = { draft = draft.copy(vibration = it) },
                )
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(draft) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Done") } },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") } },
    )
}

/**
 * Sound options: the default (when [defaultLabel] is given), the phone's alarm sounds through
 * the system picker, and the bundled tones. There is no "None" or "Silent" entry (R28).
 */
@Composable
fun ToneChoices(
    selected: ToneRef?,
    defaultLabel: String?,
    services: AlarmToneServices?,
    onSelect: (ToneRef?) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SectionTitle("Sound")
        Column(Modifier.selectableGroup()) {
            if (defaultLabel != null) {
                ChoiceRow(
                    title = "Default",
                    supporting = defaultLabel,
                    selected = selected == null,
                    onClick = { onSelect(null) },
                    previewLabel = "Preview the default sound",
                    onPreview = services?.let { s -> { s.previewTone(null) } },
                )
            }
            // The phone's sounds come before the bundled tones, so the row is not below the fold (QA).
            if (services != null) {
                val system = selected as? ToneRef.System
                ChoiceRow(
                    title = "Phone alarm sound",
                    supporting = if (system != null) services.label(system) else "Choose from your phone's alarm sounds",
                    selected = system != null,
                    onClick = { services.pickSystemTone(system) { picked -> onSelect(picked) } },
                    previewLabel = "Preview the phone alarm sound",
                    onPreview = if (system != null) ({ services.previewTone(system) }) else null,
                )
            }
            BundledTone.choices.forEach { tone ->
                val ref = ToneRef.Bundled(tone)
                ChoiceRow(
                    title = tone.label,
                    supporting = if (tone == BundledTone.FALLBACK) "Kairos's own tone" else null,
                    selected = selected == ref,
                    onClick = { onSelect(ref) },
                    previewLabel = "Preview ${tone.label}",
                    onPreview = services?.let { s -> { s.previewTone(ref) } },
                )
            }
        }
        Text(
            "If a sound can't be played, the Kairos tone rings instead.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Vibration patterns, each with its description. There is no "off" (Law 14). */
@Composable
fun VibrationChoices(selected: VibrationPatternId, services: AlarmToneServices?, onSelect: (VibrationPatternId) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SectionTitle("Vibration")
        Column(Modifier.selectableGroup()) {
            VibrationPatternId.entries.forEach { p ->
                ChoiceRow(
                    title = p.label,
                    supporting = p.description,
                    selected = selected == p,
                    onClick = { onSelect(p) },
                    previewLabel = "Preview ${p.label} vibration",
                    onPreview = services?.let { s -> { s.previewVibration(p) } },
                )
            }
        }
        Text(
            "Vibration can't be turned off, so you can feel the alarm even when the sound is low.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Settings › Alarms: the default sound for new alarms. */
@Composable
fun DefaultToneDialog(current: ToneRef?, services: AlarmToneServices?, onDismiss: () -> Unit, onSelect: (ToneRef?) -> Unit) {
    var choice by remember { mutableStateOf(current ?: ToneRef.FALLBACK) }
    DisposableEffect(Unit) { onDispose { services?.stopPreview() } }
    val scroll = rememberScrollState()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Default alarm sound") },
        text = {
            Column(Modifier.scrollHint(scroll, AlertDialogDefaults.containerColor).verticalScroll(scroll)) {
                ToneChoices(selected = choice, defaultLabel = null, services = services, onSelect = { choice = it ?: ToneRef.FALLBACK })
            }
        },
        confirmButton = { TextButton(onClick = { onSelect(choice) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Done") } },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") } },
    )
}

/** Settings › Alarms: the default vibration for new alarms. */
@Composable
fun DefaultVibrationDialog(
    current: VibrationPatternId,
    services: AlarmToneServices?,
    onDismiss: () -> Unit,
    onSelect: (VibrationPatternId) -> Unit,
) {
    var choice by remember { mutableStateOf(current) }
    DisposableEffect(Unit) { onDispose { services?.stopPreview() } }
    val scroll = rememberScrollState()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Default vibration") },
        text = {
            Column(Modifier.scrollHint(scroll, AlertDialogDefaults.containerColor).verticalScroll(scroll)) {
                VibrationChoices(selected = choice, services = services, onSelect = { choice = it })
            }
        },
        confirmButton = { TextButton(onClick = { onSelect(choice) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Done") } },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") } },
    )
}

/**
 * A scroll hint for a dialog's list (QA: a row cut off at the edge looked like the end): while
 * more lies below or above, the edge fades into the dialog's colour, so the list visibly goes on.
 * Put it before verticalScroll, so it draws over the viewport.
 */
internal fun Modifier.scrollHint(state: ScrollState, fade: Color): Modifier =
    drawWithContent {
        drawContent()
        val h = 32.dp.toPx().coerceAtMost(size.height / 3)
        if (state.canScrollForward) {
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, fade), startY = size.height - h, endY = size.height), Offset(0f, size.height - h), Size(size.width, h))
        }
        if (state.canScrollBackward) {
            drawRect(Brush.verticalGradient(listOf(fade, Color.Transparent), startY = 0f, endY = h), Offset.Zero, Size(size.width, h))
        }
    }

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
}

/**
 * A radio row: the whole row selects (one TalkBack node, role RadioButton, ≥48 dp), and an
 * optional "Preview" text button sits at the end with its own label. Text wraps at 200% font.
 */
@Composable
private fun ChoiceRow(
    title: String,
    supporting: String?,
    selected: Boolean,
    onClick: () -> Unit,
    previewLabel: String,
    onPreview: (() -> Unit)?,
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
                .padding(vertical = 4.dp),
        ) {
            RadioButton(selected = selected, onClick = null)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                if (supporting != null) {
                    Text(supporting, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (onPreview != null) {
            TextButton(
                onClick = onPreview,
                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = previewLabel },
            ) { Text("Preview") }
        }
    }
}
