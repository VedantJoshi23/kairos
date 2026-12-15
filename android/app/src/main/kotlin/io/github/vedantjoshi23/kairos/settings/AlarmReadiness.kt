package io.github.vedantjoshi23.kairos.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import io.github.vedantjoshi23.kairos.core.designsystem.KairosIcons
import io.github.vedantjoshi23.kairos.feature.location.api.ConsentApi
import io.github.vedantjoshi23.kairos.feature.location.api.ConsentKind
import io.github.vedantjoshi23.kairos.feature.location.platform.AndroidLocationAccess
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmVolume
import io.github.vedantjoshi23.kairos.feature.trip.domain.Preflight
import io.github.vedantjoshi23.kairos.feature.trip.domain.PreflightInput
import io.github.vedantjoshi23.kairos.feature.trip.domain.PreflightItem
import io.github.vedantjoshi23.kairos.feature.trip.ui.PreflightText
import io.github.vedantjoshi23.kairos.openPreflightFix
import io.github.vedantjoshi23.kairos.preflightInputOf
import kotlinx.coroutines.launch

/** One row of Settings › Alarms › Alarm readiness (UX-BRIEF §3.9, UX-20). */
internal data class ReadinessRow(val item: PreflightItem, val title: String, val ok: Boolean, val status: String)

/**
 * The four readiness rows, from the same [Preflight] evaluation the arm form runs, for a 1 km alarm
 * (UX-20). Pure: it reads [input] and changes nothing. Location permission off also counts against
 * "Precise location", because without it no precision is granted; so does a consent that is not in
 * force (`disclosureRecorded` false), which wins because the disclosure comes before any permission (DIV-027).
 */
internal object AlarmReadiness {
    /** The radius the evaluation assumes, as in the brief ("for a 1 km radius"). */
    const val RADIUS_M = 1_000.0

    fun rows(input: PreflightInput): List<ReadinessRow> {
        val found = Preflight.check(input.copy(smallestRadiusM = RADIUS_M)).map { it.item }.toSet()
        val notAgreed = PreflightItem.DISCLOSURE in found
        val noPermission = PreflightItem.LOCATION_PERMISSION in found
        val approximate = PreflightItem.PRECISION in found
        return listOf(
            ReadinessRow(
                PreflightItem.NOTIFICATIONS,
                "Notifications",
                PreflightItem.NOTIFICATIONS !in found,
                if (PreflightItem.NOTIFICATIONS in found) "Off. Alarms can't ring until notifications are on." else "On",
            ),
            ReadinessRow(
                PreflightItem.FULL_SCREEN_INTENT,
                "Full-screen alarms",
                PreflightItem.FULL_SCREEN_INTENT !in found,
                if (PreflightItem.FULL_SCREEN_INTENT in found) "Off. A loud heads-up alarm will be used instead." else "On",
            ),
            ReadinessRow(
                PreflightItem.ALARM_VOLUME,
                "Alarm volume",
                PreflightItem.ALARM_VOLUME !in found,
                volumeStatus(input, PreflightItem.ALARM_VOLUME in found),
            ),
            ReadinessRow(
                when {
                    notAgreed -> PreflightItem.DISCLOSURE
                    noPermission -> PreflightItem.LOCATION_PERMISSION
                    else -> PreflightItem.PRECISION
                },
                "Precise location",
                !notAgreed && !noPermission && !approximate,
                when {
                    notAgreed -> "Not agreed. Alarms need location."
                    noPermission -> "Location is off for Kairos."
                    approximate -> "Approximate only. Short distances may not ring in time."
                    else -> "On"
                },
            ),
        )
    }

    /** "On", "Muted. ...", or "Alarm volume is low (1 of 16). ..." (DIV-026); a warning, never a block. */
    private fun volumeStatus(input: PreflightInput, warn: Boolean): String {
        if (!warn) return "On"
        val volume = AlarmVolume(input.alarmVolume, input.alarmVolumeMax)
        return if (volume.muted) "Muted. Vibration and the screen will still wake you." else PreflightText.volume(volume)
    }

    /** What "Fix" says to TalkBack: the row's name, never just "Fix". */
    fun fixDescription(row: ReadinessRow): String = "Fix ${row.title.lowercase()}"
}

/** The system screen for the app's own permissions, where "Fix" for location ends (no prompt is possible here). */
private fun openAppDetails(ctx: Context) {
    ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(Uri.parse("package:" + ctx.packageName)))
}

/**
 * The "Alarm readiness" rows (UX-20). Read again whenever the screen resumes, so coming back from
 * a system screen shows the new state. It writes nothing; "Fix" only opens the same system screen
 * the arm form's Fix opens.
 */
@Composable
internal fun AlarmReadinessRows(consent: ConsentApi, onStartDisclosure: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var rows by remember { mutableStateOf<List<ReadinessRow>>(emptyList()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                // The rows only read the device's state; they never record, withdraw or request anything.
                val access = runCatching { AndroidLocationAccess(ctx.applicationContext).current() }.getOrNull()
                if (access != null) {
                    scope.launch {
                        val inForce = runCatching { consent.isInForce(ConsentKind.LOCATION_DISCLOSURE) }.getOrDefault(false)
                        rows = AlarmReadiness.rows(preflightInputOf(ctx, access, AlarmReadiness.RADIUS_M, inForce))
                    }
                }
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    ReadinessList(rows) { row ->
        // No consent: the disclosure comes first, never a system permission screen (DIV-027).
        if (row.item == PreflightItem.DISCLOSURE) onStartDisclosure() else openPreflightFix(row.item, ctx) { openAppDetails(ctx) }
    }
}

/** The heading and the rows; a row that is not OK has a 48 dp "Fix" named for it. */
@Composable
internal fun ReadinessList(rows: List<ReadinessRow>, onFix: (ReadinessRow) -> Unit) {
    SectionHeader("Alarm readiness")
    rows.forEach { row -> ReadinessRowItem(row, onFix = { onFix(row) }) }
}

@Composable
private fun ReadinessRowItem(row: ReadinessRow, onFix: () -> Unit) {
    SettingRow(
        headline = row.title,
        supporting = row.status,
        leading = if (row.ok) KairosIcons.CheckCircle else KairosIcons.Warning,
        trailing = if (row.ok) {
            null
        } else {
            slot {
                TextButton(
                    onClick = onFix,
                    modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = AlarmReadiness.fixDescription(row) },
                ) { Text("Fix", color = MaterialTheme.colorScheme.primary) }
            }
        },
    )
}
