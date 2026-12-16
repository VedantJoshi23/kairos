package io.github.vedantjoshi23.kairos.feature.trip.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.vedantjoshi23.kairos.core.designsystem.KairosIcons
import io.github.vedantjoshi23.kairos.core.designsystem.LocalReducedMotion
import io.github.vedantjoshi23.kairos.core.designsystem.tabular
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmContent
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmDefaults
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmTriggerMode
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmVolume
import io.github.vedantjoshi23.kairos.feature.trip.domain.ArrivalPolicy
import io.github.vedantjoshi23.kairos.feature.trip.domain.BundledTone
import io.github.vedantjoshi23.kairos.feature.trip.domain.DistanceFormat
import io.github.vedantjoshi23.kairos.feature.trip.domain.ModeHints
import io.github.vedantjoshi23.kairos.feature.trip.domain.Preflight
import io.github.vedantjoshi23.kairos.feature.trip.domain.PreflightFinding
import io.github.vedantjoshi23.kairos.feature.trip.domain.PreflightInput
import io.github.vedantjoshi23.kairos.feature.trip.domain.PreflightItem
import io.github.vedantjoshi23.kairos.feature.trip.domain.RadiusPolicy
import io.github.vedantjoshi23.kairos.feature.trip.domain.Severity
import io.github.vedantjoshi23.kairos.feature.trip.domain.TonePolicy
import io.github.vedantjoshi23.kairos.feature.trip.domain.ToneRef
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * What the sheet needs from outside BC1, supplied by app/ (composition root). [tones] and
 * [alarmDefaults] serve the alarm customisation (FEAT-ALARM-CUSTOMISATION); without [tones]
 * the bundled sounds and patterns are still offered.
 */
data class ArmContext(
    val tripDistanceM: Double?,
    val preflight: (smallestRadiusM: Double) -> PreflightInput,
    val tones: AlarmToneServices? = null,
    val alarmDefaults: AlarmDefaults = AlarmDefaults(),
    /** Where the alarms ring around, so their radii can be previewed on the map while the form is open (UX-19). */
    val previewAt: LatLng? = null,
)

/** One alarm being set up; the id keeps each card's state stable when another is removed. */
data class AlarmDraft(val id: Int, val meters: Double, val content: AlarmContentDraft = AlarmContentDraft())

/** R4: the radii already inside, the largest of them for the dialog title, and the distance it was asked at. */
private data class InsideAsk(val radiiM: List<Double>, val withinM: Double, val mode: TravelMode, val distanceM: Double)

/**
 * J3 steps 1-6: the radius is required (0.2-50 km) with a trip-scaled suggestion; the
 * travel mode is chosen (R22): preselected with the remembered [initialMode], still editable,
 * and required when nothing was ever chosen (no hidden default); a change goes to
 * [onModeChange], which remembers it (FEAT-COMMUTE-MODE §3). Pre-flight runs on every start (R26); arming inside a
 * radius asks first (R4): "Arm anyway" arms each alarm already inside as an ARRIVAL alarm, which
 * rings at the arrival distance the dialog shows (DIV-009); every other alarm is a RADIUS alarm.
 * [onStart]'s trigger modes line up with its radii. Looks per UX-BRIEF §3.5.
 *
 * Meant to fill an expanded bottom sheet: the body scrolls and the Start bar stays put.
 * [onBack] is the header back button; when null it falls back to [onCancel].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArmTripSheet(
    destinationLabel: String,
    context: ArmContext,
    initialMode: TravelMode?,
    onModeChange: (TravelMode) -> Unit,
    onStart: (mode: TravelMode, radiiM: List<Double>, contents: List<AlarmContent>, triggerModes: List<AlarmTriggerMode>) -> Unit,
    onFix: (PreflightItem) -> Unit,
    onCancel: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    var mode by remember { mutableStateOf(initialMode) }
    val suggestion = context.tripDistanceM?.let { d -> mode?.let { roundTo(RadiusPolicy.suggest(d, it), 100.0) } }
    val initial = roundTo(RadiusPolicy.initialFor(context.tripDistanceM, mode), 100.0)
    val alarms = remember { mutableStateListOf(AlarmDraft(0, initial)) }
    // An untouched first alarm follows the suggestion as the trip distance (or the mode) becomes known; an edit ends that.
    var firstTouched by remember { mutableStateOf(false) }
    LaunchedEffect(initial) {
        if (!firstTouched && alarms.size == 1 && alarms[0].meters != initial) alarms[0] = alarms[0].copy(meters = initial)
    }
    var nextId by remember { mutableStateOf(1) }
    var findings by remember { mutableStateOf<List<PreflightFinding>>(emptyList()) }
    var startAnyway by remember { mutableStateOf(false) }
    var insideAsk by remember { mutableStateOf<InsideAsk?>(null) }
    var editing by remember { mutableStateOf<Int?>(null) } // index of the alarm being typed
    var customising by remember { mutableStateOf<Int?>(null) } // index of the alarm whose details are open
    var gpsInfo by remember { mutableStateOf(false) } // the R3 location-loss hint behind the info icon

    val haptics = LocalHapticFeedback.current
    val reducedMotion = LocalReducedMotion.current
    val scroll = rememberScrollState()
    val valid = mode != null && alarms.isNotEmpty() && alarms.all { RadiusPolicy.isValid(it.meters) }
    ReportRadii("arm", context.previewAt?.let { listOf(PreviewRing(it.lat, it.lon, alarms.map { a -> a.meters })) }.orEmpty())

    // Haptics per §1.8: Confirm on a successful start, Reject on a blocked pre-flight.
    // Compose 1.7 has neither type, so both use LongPress.
    fun start(radii: List<Double>, triggerModes: List<AlarmTriggerMode> = radii.map { AlarmTriggerMode.RADIUS }) {
        val chosen = mode ?: return // R22: never armed without a chosen mode
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        onStart(chosen, radii, alarms.map { it.content.toContent(context.alarmDefaults.vibration) }, triggerModes)
    }

    /** R26 with R28: names of alarms whose resolved tone can't be opened now (a warning, never a block). */
    fun unplayableTones(): List<String> {
        val tones = context.tones ?: return emptyList()
        return alarms.filter { d ->
            val tone = TonePolicy.resolve(d.content.tone, null, context.alarmDefaults.tone)
            tone !is ToneRef.Bundled && !tones.canPlay(tone)
        }.map { it.content.displayName(it.meters) }
    }

    fun pressStart() {
        val chosen = mode ?: return
        val radii = alarms.map { it.meters }
        // R26: every press reruns every check.
        val result = Preflight.check(context.preflight(radii.min()).copy(unplayableToneAlarms = unplayableTones()))
        if (!Preflight.canStart(result)) {
            findings = result
            startAnyway = false
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            return
        }
        // Warnings only: show them first, and start on a second tap that sees the same warnings.
        if (result.isNotEmpty() && !(startAnyway && findings == result)) {
            findings = result
            startAnyway = true
            return
        }
        findings = result
        val distance = context.tripDistanceM
        val inside = distance?.let { ArrivalPolicy.radiiAlreadyInside(it, radii) }.orEmpty()
        if (distance != null && inside.isNotEmpty()) insideAsk = InsideAsk(radii, inside.max(), chosen, distance) else start(radii)
    }

    LaunchedEffect(findings) {
        if (findings.isNotEmpty()) {
            if (reducedMotion) scroll.scrollTo(scroll.maxValue) else scroll.animateScrollTo(scroll.maxValue)
        }
    }

    // Full height, so the sheet always reaches the top and the Start bar sits at the bottom (proxy review P0-1).
    Column(Modifier.fillMaxWidth().fillMaxHeight()) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(scroll)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack ?: onCancel) {
                    Icon(KairosIcons.ArrowBack, contentDescription = "Back to pin")
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    "Wake me near $destinationLabel",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
            }

            Text("How are you travelling?", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            ModePicker(mode = mode, onSelect = {
                mode = it
                onModeChange(it)
            })
            val current = mode
            if (current == null) {
                Text(
                    "Choose how you're travelling to start the trip.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                // FEAT-COMMUTE-MODE §3: R17 in words under the mode, and R3 behind the info icon.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        ModeHints.arrival(current, alarms.map { it.meters }),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { gpsInfo = !gpsInfo }) {
                        Icon(
                            KairosIcons.Info,
                            contentDescription = if (gpsInfo) "Hide what happens if GPS drops" else "What happens if GPS drops",
                        )
                    }
                }
                if (gpsInfo) {
                    Text(
                        ModeHints.locationLoss(current),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Alarms", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Each alarm rings once when you're within its distance of the destination.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            alarms.forEachIndexed { i, draft ->
                key(draft.id) {
                    AlarmCard(
                        index = i,
                        meters = draft.meters,
                        content = draft.content,
                        toneLabel = context.tones?.label(draft.content.tone ?: context.alarmDefaults.tone)
                            ?: (draft.content.tone as? ToneRef.Bundled)?.tone?.label ?: BundledTone.FALLBACK.label,
                        vibrationLabel = (draft.content.vibration ?: context.alarmDefaults.vibration).label,
                        removable = alarms.size >= 2,
                        onChange = { m ->
                            if (i == 0) firstTouched = true
                            alarms[i] = draft.copy(meters = m)
                        },
                        onEdit = { editing = i },
                        onCustomise = { customising = i },
                        onRemove = {
                            firstTouched = true
                            alarms.removeAt(i)
                        },
                    )
                    val hintMode = mode
                    if (i == 0 && hintMode != null) {
                        // FEAT-COMMUTE-MODE §3: the suggestion and why, from RadiusPolicy.
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                ModeHints.radius(hintMode, suggestion),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            if (suggestion != null && abs(draft.meters - suggestion) > 1.0) {
                                TextButton(
                                    onClick = { alarms[0] = alarms[0].copy(meters = suggestion) },
                                    modifier = Modifier.semantics { contentDescription = "Use ${DistanceFormat.radius(suggestion)} for alarm 1" },
                                ) { Text("Use") }
                            }
                        }
                    }
                }
            }

            // DIV-008: a stop has 1-3 alarms (FEAT-ARRIVAL-ALARM §3; FEAT-ERRAND-TRIP §3).
            AddAlarmButton(count = alarms.size) {
                alarms.add(AlarmDraft(nextId, nextAlarmRadius(alarms.map { it.meters })))
                nextId += 1
            }

            if (findings.isNotEmpty()) {
                Text("Before you go", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
                // One location row: when both are missing, the permission row's Fix runs disclosure-then-permission.
                val shown = if (findings.any { it.item == PreflightItem.LOCATION_PERMISSION }) findings.filterNot { it.item == PreflightItem.DISCLOSURE } else findings
                shown.forEach { f -> FindingItem(f, onFix = { onFix(f.item) }) }
            }
        }

        // Sticky action bar.
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                // B4: the first tap with warnings only shows them; say so beside the button, so the
                // second tap reads as a choice, not a missed tap (UX-BRIEF §3.5).
                if (startAnyway) {
                    Text(
                        "Check the warnings above, then tap Start anyway.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                val label = if (startAnyway) "Start anyway" else "Start trip"
                val description = "$label with alarms at ${listOfDistances(alarms.map { it.meters })}"
                Button(
                    onClick = { pressStart() },
                    enabled = valid,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(16.dp)
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .semantics { contentDescription = description },
                ) {
                    Icon(KairosIcons.AlarmOn, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(label)
                }
            }
        }
    }

    editing?.let { i ->
        val current = alarms.getOrNull(i)
        if (current == null) {
            editing = null
        } else {
            DistanceDialog(
                index = i,
                initialM = current.meters,
                onDismiss = { editing = null },
                onConfirm = { m ->
                    if (i < alarms.size) {
                        if (i == 0) firstTouched = true
                        alarms[i] = alarms[i].copy(meters = m)
                    }
                    editing = null
                },
            )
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
                    if (i < alarms.size) alarms[i] = alarms[i].copy(content = content)
                    customising = null
                    // A changed tone may have cleared or caused a tone warning: re-check on the next Start.
                    if (findings.any { it.item == PreflightItem.ALARM_TONE }) startAnyway = false
                },
            )
        }
    }

    insideAsk?.let { ask ->
        AlertDialog(
            onDismissRequest = { insideAsk = null },
            title = { Text("You're already within ${DistanceFormat.radius(ask.withinM)}") },
            text = {
                Text(
                    "Change the distance, or arm anyway. It will then ring when you're about " +
                        "${DistanceFormat.radius(ArrivalPolicy.forRadii(ask.mode, ask.radiiM))} away.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    insideAsk = null
                    // R4: the alarms already inside ring at the arrival distance shown above (DIV-009).
                    start(ask.radiiM, ArrivalPolicy.triggerModesForArmAnyway(ask.distanceM, ask.radiiM))
                }) { Text("Arm anyway") }
            },
            dismissButton = { TextButton(onClick = { insideAsk = null }) { Text("Change distance") } },
        )
    }
}

/**
 * Four segments; at font scale 1.5 or more a 2 x 2 grid of chips so no label truncates.
 * [mode] null selects nothing (R22: no hidden default before the first choice).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ModePicker(mode: TravelMode?, onSelect: (TravelMode) -> Unit) {
    val modes = TravelMode.entries
    if (LocalDensity.current.fontScale >= REFLOW_FONT_SCALE) {
        ModeChips(selected = mode, onSelect = onSelect)
    } else {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            modes.forEachIndexed { i, m ->
                SegmentedButton(
                    selected = m == mode,
                    onClick = { onSelect(m) },
                    shape = SegmentedButtonDefaults.itemShape(index = i, count = modes.size),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    icon = { Icon(modeIcon(m), contentDescription = null, modifier = Modifier.size(18.dp)) },
                    label = { Text(ModeHints.label(m)) },
                )
            }
        }
    }
}

@Composable
internal fun AlarmCard(
    index: Int,
    meters: Double,
    content: AlarmContentDraft,
    toneLabel: String,
    vibrationLabel: String,
    removable: Boolean,
    onChange: (Double) -> Unit,
    onEdit: () -> Unit,
    onCustomise: () -> Unit,
    onRemove: () -> Unit,
) {
    val invalid = !RadiusPolicy.isValid(meters)
    val n = index + 1
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        border = if (invalid) BorderStroke(1.dp, MaterialTheme.colorScheme.error) else null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(28.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "$n",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.clearAndSetSemantics { contentDescription = "Alarm $n" },
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    DistanceFormat.radius(meters),
                    style = MaterialTheme.typography.headlineSmall.tabular,
                    color = if (invalid) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onEdit) {
                    Icon(KairosIcons.Edit, contentDescription = "Type a distance for alarm $n")
                }
                if (removable) {
                    IconButton(onClick = onRemove) {
                        Icon(KairosIcons.Delete, contentDescription = "Remove alarm $n")
                    }
                }
            }
            LogSlider(meters = meters, alarmNumber = n, onChange = onChange)
            if (invalid) {
                Text(
                    "Choose between 0.2 and 50 km",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            AlarmDetailsRow(
                name = content.displayName(meters),
                description = content.description.trim().ifBlank { null },
                sound = "$toneLabel · $vibrationLabel vibration",
                alarmNumber = n,
                onClick = onCustomise,
            )
        }
    }
}

/**
 * The alarm's name, description, sound and vibration at a glance; tapping opens the editor
 * (FEAT-ALARM-CUSTOMISATION §3). One TalkBack node with a click label; ≥48 dp; wraps at 200%.
 */
@Composable
private fun AlarmDetailsRow(name: String, description: String?, sound: String, alarmNumber: Int, onClick: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(onClickLabel = "Edit name, sound and vibration for alarm $alarmNumber", role = Role.Button, onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(name, style = MaterialTheme.typography.titleSmall)
                if (description != null) {
                    Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(sound, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(KairosIcons.ChevronRight, contentDescription = null)
        }
    }
}

/**
 * A log-scale slider over 0.2-50 km that snaps to 0.1 km below 1 km, 0.5 km to 10 km and
 * 1 km above. TalkBack sees the snap list, so one increment is one snap step, and hears the
 * formatted value.
 */
@Composable
private fun LogSlider(meters: Double, alarmNumber: Int, onChange: (Double) -> Unit) {
    val position = LogScale.position(meters)
    val snapIndex = LogScale.nearestIndex(meters)
    val last = LogScale.SNAPS.size - 1
    Box(
        Modifier.fillMaxWidth().clearAndSetSemantics {
            contentDescription = "Distance for alarm $alarmNumber"
            stateDescription = DistanceFormat.radius(meters)
            progressBarRangeInfo = ProgressBarRangeInfo(snapIndex.toFloat(), 0f..last.toFloat(), steps = last - 1)
            setProgress { target ->
                onChange(LogScale.SNAPS[target.roundToInt().coerceIn(0, last)])
                true
            }
        },
    ) {
        Column {
            Slider(
                value = position,
                onValueChange = { onChange(LogScale.snap(LogScale.meters(it))) },
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Text("200 m", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                Text("50 km", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private object LogScale {
    private val SPAN = ln(RadiusPolicy.MAX_M / RadiusPolicy.MIN_M)

    /** Every value the slider can land on, smallest first. */
    val SNAPS: List<Double> = buildList {
        var m = RadiusPolicy.MIN_M
        while (m < 1_000.0) {
            add(m)
            m += 100.0
        }
        m = 1_000.0
        while (m <= 10_000.0) {
            add(m)
            m += 500.0
        }
        m = 11_000.0
        while (m <= RadiusPolicy.MAX_M) {
            add(m)
            m += 1_000.0
        }
    }

    fun position(meters: Double): Float =
        (ln(meters.coerceIn(RadiusPolicy.MIN_M, RadiusPolicy.MAX_M) / RadiusPolicy.MIN_M) / SPAN).toFloat().coerceIn(0f, 1f)

    fun meters(position: Float): Double = RadiusPolicy.MIN_M * (RadiusPolicy.MAX_M / RadiusPolicy.MIN_M).pow(position.toDouble())

    fun snap(meters: Double): Double {
        val step = when {
            meters < 1_000.0 -> 100.0
            meters <= 10_000.0 -> 500.0
            else -> 1_000.0
        }
        return roundTo(meters, step).coerceIn(RadiusPolicy.MIN_M, RadiusPolicy.MAX_M)
    }

    fun nearestIndex(meters: Double): Int = SNAPS.indices.minBy { abs(SNAPS[it] - meters) }
}

internal fun roundTo(value: Double, step: Double): Double = (value / step).roundToInt() * step

/** The edit dialog: a typed distance in km. Out-of-range values are kept and shown as an error on the card. */
@Composable
internal fun DistanceDialog(index: Int, initialM: Double, onDismiss: () -> Unit, onConfirm: (Double) -> Unit) {
    var text by remember {
        mutableStateOf(String.format(Locale.US, "%.2f", initialM / 1_000.0).trimEnd('0').trimEnd('.'))
    }
    val km = text.trim().replace(',', '.').toDoubleOrNull()
    val inRange = km != null && RadiusPolicy.isValid(km * 1_000.0)
    val confirm = { km?.takeIf { it > 0 }?.let { onConfirm(it * 1_000.0) } }
    AlertDialog(
        onDismissRequest = onDismiss,
        // QA: the keyboard covered Done. The dialog keeps above the keyboard, and the keyboard's
        // own Done key confirms too.
        modifier = Modifier.imePadding(),
        title = { Text("Distance for alarm ${index + 1}") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Distance in km") },
                supportingText = { Text("Between 0.2 and 50 km") },
                isError = !inRange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { confirm() }),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { confirm() }, enabled = km != null && km > 0, modifier = Modifier.heightIn(min = 48.dp)) { Text("Done") }
        },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") } },
    )
}

@Composable
internal fun FindingItem(f: PreflightFinding, onFix: () -> Unit) {
    val block = f.severity == Severity.BLOCK
    ListItem(
        headlineContent = { Text(PreflightText.finding(f)) },
        leadingContent = {
            Icon(
                if (block) KairosIcons.ErrorFilled else KairosIcons.WarningFilled,
                contentDescription = if (block) "Needed" else "Warning",
                tint = if (block) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
            )
        },
        // A tone warning has nothing to fix outside the form: the fallback tone covers it (R28).
        trailingContent = if (f.item == PreflightItem.ALARM_TONE) null else slotOf { TextButton(onClick = onFix) { Text("Fix") } },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium),
    )
}

/** "10 km", "10 km and 2 km", "10 km, 5 km and 2 km". */
internal fun listOfDistances(radiiM: List<Double>): String {
    val parts = radiiM.map { DistanceFormat.radius(it) }
    return if (parts.size <= 1) parts.joinToString() else parts.dropLast(1).joinToString(", ") + " and " + parts.last()
}

object PreflightText {
    fun of(item: PreflightItem): String = when (item) {
        PreflightItem.DISCLOSURE -> "review how Kairos uses location"
        PreflightItem.LOCATION_PERMISSION -> "allow location access"
        PreflightItem.SYSTEM_LOCATION -> "turn on location"
        PreflightItem.FIX_SOURCE -> "Google Play services is required for location"
        PreflightItem.PRECISION -> "allow precise location so short distances work"
        PreflightItem.NOTIFICATIONS -> "allow notifications so the alarm can ring"
        PreflightItem.ALARM_VOLUME -> "alarm volume is low; vibration and the screen will still wake you"
        PreflightItem.FULL_SCREEN_INTENT -> "full-screen alarms are off; a loud heads-up alarm will be used"
        PreflightItem.ALARM_TONE -> "a chosen alarm tone can't be played; the Kairos tone will ring instead"
    }

    /** The R28 tone warning with the alarm names (FEAT-ALARM-CUSTOMISATION §3). */
    fun finding(f: PreflightFinding): String = when {
        f.item == PreflightItem.ALARM_VOLUME && f.volume != null -> volume(checkNotNull(f.volume))
        f.item != PreflightItem.ALARM_TONE || f.alarmNames.isEmpty() -> sentence(f.item)
        f.alarmNames.size == 1 -> "${f.alarmNames.single()}'s tone can't be played. The Kairos tone will ring instead."
        else -> "The tones for ${f.alarmNames.dropLast(1).joinToString(", ")} and ${f.alarmNames.last()} can't be played. " +
            "The Kairos tone will ring instead."
    }

    /** The alarm-volume warning, naming the level (DIV-026): "Alarm volume is low (1 of 16). ...". */
    fun volume(v: AlarmVolume): String = if (v.muted) {
        "Alarm volume is muted. Vibration and the screen will still wake you."
    } else {
        "Alarm volume is low (${v.level} of ${v.max}). You may not hear the alarm. Vibration and the screen will still wake you."
    }

    /** [of] as a sentence: capitalised, ending with a full stop (UX-BRIEF §3.5). */
    fun sentence(item: PreflightItem): String = of(item).replaceFirstChar { it.uppercase() } + "."
}

/** Types a lambda as a composable slot. */
private fun slotOf(content: @Composable () -> Unit): @Composable () -> Unit = content
