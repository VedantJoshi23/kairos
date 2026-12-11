package io.github.vedantjoshi23.kairos.feature.trip.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.vedantjoshi23.kairos.core.designsystem.KairosIcons
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmDefaults
import io.github.vedantjoshi23.kairos.feature.trip.domain.ChecklistItem
import io.github.vedantjoshi23.kairos.feature.trip.domain.PlanRules
import io.github.vedantjoshi23.kairos.feature.trip.domain.Preflight
import io.github.vedantjoshi23.kairos.feature.trip.domain.PreflightFinding
import io.github.vedantjoshi23.kairos.feature.trip.domain.PreflightInput
import io.github.vedantjoshi23.kairos.feature.trip.domain.RadiusPolicy
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopPrompt
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopState

/**
 * What the plan sheet and the stop editor need from outside BC1, supplied by app/ (the
 * composition root): the straight-line distance from the last known position to a point
 * (null without a fix), the R26 inputs, and the alarm customisation services.
 */
data class PlanContext(
    val distanceToM: (lat: Double, lon: Double) -> Double?,
    val preflight: (smallestRadiusM: Double) -> PreflightInput,
    val tones: AlarmToneServices? = null,
    val alarmDefaults: AlarmDefaults = AlarmDefaults(),
)

/**
 * One live stop of a running errand trip, as the trip card and the stop list show it.
 * [distanceM] is straight-line from the last fix (Law 2); [prompt] is what Remove and Done
 * here ask first (DOM-TRIP `needsConfirmation`). Device-only (Law 5).
 */
data class TripStopView(
    val id: String,
    val name: String,
    val state: StopState,
    val note: String?,
    val items: List<ChecklistItem>,
    val distanceM: Double?,
    val armedRadiiM: List<Double>,
    val prompt: StopPrompt,
    val isNext: Boolean,
) {
    override fun toString(): String = "TripStopView(id=$id, state=$state, items=${items.size})"
}

/** A new alarm's distance: the smaller of 2 km and half the smallest so far, never under 200 m (UX-BRIEF §3.5). */
internal fun nextAlarmRadius(radiiM: List<Double>): Double = maxOf(RadiusPolicy.MIN_M, minOf(2_000.0, (radiiM.minOrNull() ?: 4_000.0) / 2))

/**
 * "Add another alarm", disabled at three with the reason under it (DIV-008; FEAT-ERRAND-TRIP
 * §3: 1-3 alarms per stop). ≥48 dp; the reason is read with the button.
 */
@Composable
internal fun AddAlarmButton(count: Int, onAdd: () -> Unit) {
    val canAdd = PlanRules.canAddAlarm(count)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedButton(onClick = onAdd, enabled = canAdd, modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(KairosIcons.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Add another alarm")
        }
        if (!canAdd) CapNote(PlanRules.ALARMS_CAP_TEXT)
    }
}

/** Why an add button is disabled: "Up to 3 alarms per stop". */
@Composable
internal fun CapNote(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A stop's number in the visit order, as the map marker shows it. TalkBack reads "Stop N". */
@Composable
internal fun StopNumber(number: Int, modifier: Modifier = Modifier) {
    Box(
        modifier.size(32.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "$number",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.clearAndSetSemantics { contentDescription = "Stop $number" },
        )
    }
}

/** How a done stop is dimmed in the stop list (DIV-010 ruling). */
internal const val DONE_ALPHA = 0.6f

/** A done stop's mark in place of its number: a check in the same 32 dp circle. The row carries the TalkBack text. */
@Composable
internal fun DoneMark(modifier: Modifier = Modifier) {
    Box(
        modifier.size(32.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(KairosIcons.CheckCircleFilled, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(20.dp))
    }
}

/**
 * The sheet's sticky primary action (UX-BRIEF §3.5): full width, 56 dp, above the navigation
 * bar, with a divider on top. [description] is what TalkBack reads.
 */
@Composable
internal fun StickyAction(label: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Button(
                onClick = onClick,
                enabled = enabled,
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

/**
 * R26 for the plan and a stop added mid-trip: every press reruns every check. A block stops
 * it; warnings show first, and a second press that sees the same warnings goes on (UX-BRIEF
 * §3.5, "Start anyway").
 */
@Stable
internal class PreflightGate {
    var findings by mutableStateOf<List<PreflightFinding>>(emptyList())
        private set
    var anyway by mutableStateOf(false)
        private set

    /** True when the caller may go on. */
    fun pass(result: List<PreflightFinding>): Boolean {
        val goOn = Preflight.canStart(result) && (result.isEmpty() || (anyway && findings == result))
        anyway = Preflight.canStart(result) && result.isNotEmpty()
        findings = result
        return goOn
    }

    /** A change that may clear or cause a warning: the next press checks again before going on. */
    fun reset() {
        anyway = false
    }
}
