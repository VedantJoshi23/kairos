package io.github.vedantjoshi23.kairos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.vedantjoshi23.kairos.core.designsystem.KairosIcons
import io.github.vedantjoshi23.kairos.core.designsystem.tabular
import io.github.vedantjoshi23.kairos.feature.trip.domain.TripCardText
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService

/**
 * The pin's actions. Without a plan: "Wake me here" (the one-stop arm form, unchanged) and
 * "Add stop", which starts an errand plan. With a plan, the main action adds the pin as the
 * next stop (FEAT-ERRAND-TRIP §2, the 'Wake me' handoff).
 */
@Composable
internal fun PinActions(label: String, planCount: Int, onWakeMe: () -> Unit, onAddStop: (() -> Unit)?) {
    val addAsNext = planCount > 0 && onAddStop != null
    Button(
        onClick = if (addAsNext) onAddStop ?: onWakeMe else onWakeMe,
        modifier = Modifier.fillMaxWidth().height(56.dp).semantics {
            contentDescription = if (addAsNext) "Add $label as stop ${planCount + 1}" else "Set arrival alarm for $label"
        },
        shape = MaterialTheme.shapes.large,
    ) {
        Icon(KairosIcons.AlarmAdd, null)
        Spacer(Modifier.width(8.dp))
        Text(if (addAsNext) "Add as stop ${planCount + 1}" else "Wake me here", style = MaterialTheme.typography.labelLarge)
    }
    if (!addAsNext && onAddStop != null) {
        OutlinedButton(
            onClick = onAddStop,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(top = 8.dp).semantics { contentDescription = "Add $label as a stop of an errand with several stops" },
            shape = MaterialTheme.shapes.large,
        ) {
            Text("Add stop", style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** The one-destination rows: straight-line distance (Law 2) and the next alarm, no ETA (§3.6). */
@Composable
internal fun DestinationRows(distanceM: Double?, alarms: CardAlarms) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (distanceM != null) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(formatDistance(distanceM), style = MaterialTheme.typography.displaySmall.tabular)
                Text("to destination", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Text("Waiting for location…", style = MaterialTheme.typography.titleMedium)
            }
        }
        val line = TripCardText.nextAlarm(distanceM, alarms.armedRadiiM, alarms.snoozed, alarms.ringsNearM)
        Text(line, style = MaterialTheme.typography.bodyMedium.tabular)
    }
}

/** "End this trip?" (§3.6): also used when the last stop with an active alarm is removed (FEAT-ERRAND-TRIP §3). */
@Composable
internal fun EndTripDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("End this trip?") },
        text = { Text("Your armed alarms will be turned off.") },
        confirmButton = { TextButton(onClick = onConfirm) { Text("End trip") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Keep trip") } },
    )
}

/** What the trip card says about the alarms (UX-BRIEF §3.6): waiting, snoozed, and "rings near the stop". */
internal data class CardAlarms(val armedRadiiM: List<Double>, val snoozed: Int = 0, val ringsNearM: Double? = null) {
    companion object {
        fun of(t: TripService.Companion.Status) = CardAlarms(t.armedRadiiM, t.snoozed, t.ringsNearM)
    }
}

/** The trip notification's "End trip" opened the app (TripService.ACTION_CONFIRM_END). */
internal fun asksToConfirmEnd(intent: android.content.Intent?): Boolean = intent?.action == TripService.ACTION_CONFIRM_END

/**
 * The trip notification's "End trip" (TripService.endAction): the trip card's "End this trip?"
 * dialog. With no trip running any more, the request is dropped.
 */
@Composable
internal fun NotificationEndTripDialog(requested: Boolean, tripActive: Boolean, onClose: () -> Unit, onEnd: () -> Unit) {
    if (!requested) return
    if (!tripActive) {
        SideEffect { onClose() }
        return
    }
    EndTripDialog(onDismiss = onClose) {
        onClose()
        onEnd()
    }
}
