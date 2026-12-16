@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package io.github.vedantjoshi23.kairos.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import io.github.vedantjoshi23.kairos.CrashGuard
import io.github.vedantjoshi23.kairos.DisclosureRequest
import io.github.vedantjoshi23.kairos.core.designsystem.KairosIcons
import io.github.vedantjoshi23.kairos.core.designsystem.ThemeMode
import io.github.vedantjoshi23.kairos.core.designsystem.systemAnimationsOff
import io.github.vedantjoshi23.kairos.feature.location.api.ConsentKind
import io.github.vedantjoshi23.kairos.feature.map.ui.SkinNames
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmDefaults
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlertKind
import io.github.vedantjoshi23.kairos.feature.trip.platform.AlarmActivity
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripAlarmDefaults
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripLockScreen
import io.github.vedantjoshi23.kairos.feature.trip.ui.DefaultToneDialog
import io.github.vedantjoshi23.kairos.feature.trip.ui.DefaultVibrationDialog
import io.github.vedantjoshi23.kairos.rememberAlarmToneServices
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Settings root (UX-BRIEF §3.9): Map, Appearance, Alarms, Privacy, About, Diagnostics, Developer (debug only). */
@Composable
internal fun SettingsScreen(deps: SettingsDeps, onBack: () -> Unit, onNavigate: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = rememberSnackbar()
    val clipboard = LocalClipboardManager.current

    val skinFlow = remember(deps) { deps.settings.skin(deps.defaultSkin) }
    val flatFlow = remember(deps) { deps.settings.flat(deps.prefers2D) }
    val skinId by skinFlow.collectAsState(initial = deps.defaultSkin)
    val flat by flatFlow.collectAsState(initial = deps.prefers2D)
    val theme by deps.settings.theme.collectAsState(initial = ThemeMode.SYSTEM)
    val reduceMotion by deps.settings.reduceMotion.collectAsState(initial = false)
    val tripActive by deps.tripActive.collectAsState()
    val systemMotionOff = remember { systemAnimationsOff(context) }
    val hasCrash = remember { CrashGuard.lastCrash(context) != null }

    // Location consent, read from ConsentApi; refreshed after a withdrawal.
    var consentVersion by remember { mutableIntStateOf(0) }
    var consentInForce by remember { mutableStateOf<Boolean?>(null) }
    var consentAt by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(consentVersion) {
        consentInForce = deps.consent.isInForce(ConsentKind.LOCATION_DISCLOSURE)
        consentAt = deps.consent.recordedAtMillis(ConsentKind.LOCATION_DISCLOSURE)
    }
    var confirmWithdraw by remember { mutableStateOf(false) }
    val alarmTones = rememberAlarmToneServices()
    val alarmDefaultsFlow = remember { TripAlarmDefaults.flow(context) }
    val alarmDefaults by alarmDefaultsFlow.collectAsState(initial = AlarmDefaults())
    var editTone by remember { mutableStateOf(false) }
    val lockScreenFlow = remember { TripLockScreen.flow(context) }
    val showStopDetails by lockScreenFlow.collectAsState(initial = true)
    var editVibration by remember { mutableStateOf(false) }

    SettingsScaffold(title = "Settings", onBack = onBack, snackbar = snackbar) {
        // 1. Map
        SectionHeader("Map")
        SettingRow(
            headline = "Map style",
            supporting = SkinNames.of(skinId),
            leading = KairosIcons.Layers,
            trailing = chevron,
            modifier = Modifier.clickable { onNavigate(SettingsRoutes.STYLE) },
        )
        SwitchRow(
            headline = "Flat 2D for 3D styles",
            supporting = if (deps.prefers2D) "Smoother on older phones.\nRecommended for this phone" else "Smoother on older phones.",
            checked = flat,
            leading = KairosIcons.Map,
            onChange = { on -> scope.launch { deps.settings.setFlat(on) } },
        )

        // 2. Appearance
        SectionHeader("Appearance")
        ListItem(
            headlineContent = { Text("Theme") },
            leadingContent = { Icon(KairosIcons.DarkMode, contentDescription = null) },
            supportingContent = {
                val modes = listOf(ThemeMode.SYSTEM to "System", ThemeMode.LIGHT to "Light", ThemeMode.DARK to "Dark")
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    modes.forEachIndexed { index, (mode, label) ->
                        SegmentedButton(
                            selected = theme == mode,
                            onClick = { scope.launch { deps.settings.setTheme(mode) } },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                        ) { Text(label) }
                    }
                }
            },
            modifier = Modifier.heightIn(min = 56.dp),
        )
        SwitchRow(
            headline = "Reduce motion",
            supporting = "Turns off map and screen animations. Always on when system animations are off.",
            checked = reduceMotion || systemMotionOff,
            enabled = !systemMotionOff,
            leading = KairosIcons.MotionPhotosOff,
            onChange = { on -> scope.launch { deps.settings.setReduceMotion(on) } },
        )

        // 3. Alarms; the readiness rows are UX-20. Defaults for new alarms (FEAT-ALARM-CUSTOMISATION §3).
        SectionHeader("Alarms")
        SettingRow(
            headline = "Default alarm sound",
            supporting = alarmTones.label(alarmDefaults.tone),
            leading = KairosIcons.Alarm,
            trailing = chevron,
            modifier = Modifier.clickable(onClickLabel = "Change the default alarm sound") { editTone = true },
        )
        SettingRow(
            headline = "Default vibration",
            supporting = alarmDefaults.vibration.label + "\nAlways on, so you can feel the alarm",
            leading = KairosIcons.AlarmOn,
            trailing = chevron,
            modifier = Modifier.clickable(onClickLabel = "Change the default vibration") { editVibration = true },
        )
        SettingRow(headline = "Snooze", supporting = "2 minutes", leading = KairosIcons.Snooze)
        AlarmReadinessRows(deps.consent) {
            DisclosureRequest.request()
            onBack()
        }
        // FEAT-ERRAND-TRIP §3 "Lock-screen privacy", default on. Dismiss and Snooze work either way.
        SwitchRow(
            headline = "Show stop details on the lock screen",
            supporting = "Notes and checklists on the alarm screen before you unlock. When off, it shows the stop and alarm only.",
            checked = showStopDetails,
            leading = KairosIcons.Policy,
            onChange = { on -> scope.launch { TripLockScreen.set(context, on) } },
        )

        // 4. Privacy
        SectionHeader("Privacy")
        val inForce = consentInForce == true
        val consentText = when (consentInForce) {
            null -> null
            true -> consentAt?.let { "Agreed on ${formatDate(it)}" } ?: "Agreed"
            false -> "Not agreed"
        }
        SettingRow(
            headline = "Location consent",
            supporting = if (inForce && tripActive) listOfNotNull(consentText, "End your trip to withdraw").joinToString("\n") else consentText,
            leading = KairosIcons.MyLocation,
            trailing = if (!inForce) {
                null
            } else {
                slot {
                    TextButton(onClick = { confirmWithdraw = true }, enabled = !tripActive) { Text("Withdraw") }
                }
            },
        )
        SettingRow(
            headline = "Privacy policy",
            leading = KairosIcons.Policy,
            trailing = { Icon(KairosIcons.OpenInNew, contentDescription = null) },
            modifier = Modifier.clickable(onClickLabel = "Open privacy policy") {
                if (!openUrl(context, Links.PRIVACY_POLICY)) scope.launch { snackbar.showSnackbar("No app can open this link") }
            },
        )
        // Law 6: delete trip history, or erase everything Kairos keeps on this phone (FEAT-LOCAL-ERASURE).
        ErasureSettings(deps.consent, tripActive)

        // 5. About
        SectionHeader("About")
        val version = "${deps.versionName} (${deps.versionCode})"
        SettingRow(
            headline = "Version",
            supporting = version,
            leading = KairosIcons.Info,
            modifier = Modifier.combinedClickable(
                onClickLabel = null,
                onLongClickLabel = "Copy version",
                onLongClick = {
                    clipboard.setText(AnnotatedString(version))
                    scope.launch { snackbar.showSnackbar("Version copied") }
                },
                onClick = {},
            ),
        )
        TourSettingRow(tripActive, deps.onShowTour)
        SettingRow(
            headline = "Map data and credits",
            leading = KairosIcons.Map,
            trailing = chevron,
            modifier = Modifier.clickable { onNavigate(SettingsRoutes.ABOUT) },
        )
        SettingRow(
            headline = "Open-source licences",
            leading = KairosIcons.License,
            trailing = chevron,
            modifier = Modifier.clickable { onNavigate(SettingsRoutes.LICENCES) },
        )
        SettingRow(
            headline = "Source code and specs",
            leading = KairosIcons.Code,
            trailing = { Icon(KairosIcons.OpenInNew, contentDescription = null) },
            modifier = Modifier.clickable(onClickLabel = "Open source code") {
                if (!openUrl(context, Links.SOURCE)) scope.launch { snackbar.showSnackbar("No app can open this link") }
            },
        )

        // 6. Diagnostics
        SectionHeader("Diagnostics")
        SettingRow(
            headline = "Crash reports",
            supporting = if (hasCrash) "1 saved report" else "None",
            leading = KairosIcons.BugReport,
            trailing = chevron,
            modifier = Modifier.clickable { onNavigate(SettingsRoutes.CRASH) },
        )

        // 7. Developer (debug builds only)
        if (deps.isDebug) {
            SectionHeader("Developer")
            Text(
                "The movement simulator lives on the trip card while a trip is running.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp).heightIn(min = 56.dp),
            )
            // Design QA only: opens each alarm screen with no trip behind it, so its buttons do nothing.
            listOf(
                AlertKind.ARRIVAL to "Preview arrival alarm",
                AlertKind.LOCATION_LOST to "Preview location-lost alarm",
                AlertKind.TRIP_INTERRUPTED to "Preview interrupted alarm",
                AlertKind.STALE_TRIP_PROMPT to "Preview still-travelling prompt",
            ).forEach { (kind, label) ->
                SettingRow(
                    headline = label,
                    leading = KairosIcons.Alarm,
                    modifier = Modifier.clickable {
                        context.startActivity(AlarmActivity.intent(context, kind, alarmId = null, radiusM = 10_000.0, distanceM = 9_600.0))
                    },
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (editTone) {
        DefaultToneDialog(
            current = alarmDefaults.tone,
            services = alarmTones,
            onDismiss = { editTone = false },
            onSelect = { tone ->
                editTone = false
                scope.launch { TripAlarmDefaults.setAlarmDefaults(context, tone, alarmDefaults.vibration) }
            },
        )
    }
    if (editVibration) {
        DefaultVibrationDialog(
            current = alarmDefaults.vibration,
            services = alarmTones,
            onDismiss = { editVibration = false },
            onSelect = { pattern ->
                editVibration = false
                scope.launch { TripAlarmDefaults.setAlarmDefaults(context, alarmDefaults.tone, pattern) }
            },
        )
    }

    if (confirmWithdraw) {
        AlertDialog(
            onDismissRequest = { confirmWithdraw = false },
            title = { Text("Withdraw location consent?") },
            text = {
                Column {
                    Text(
                        "Kairos will stop collecting location. You'll see this notice again the next time you use a location feature. " +
                            "To also remove Android's permission, open system settings.",
                    )
                    // Neutral action (AlertDialog has no neutral slot; kept here so it wraps at large fonts).
                    TextButton(
                        onClick = {
                            confirmWithdraw = false
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                                )
                            }
                        },
                        modifier = Modifier.padding(top = 8.dp),
                    ) { Text("Open system settings") }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmWithdraw = false
                        // Effects are exactly FEAT-LOCATION-CONSENT §3 as ConsentApi implements them (DIV-005).
                        scope.launch {
                            deps.consent.withdraw(ConsentKind.LOCATION_DISCLOSURE)
                            consentVersion++
                        }
                    },
                    // A trip may have started while the dialog was open (DIV-005 open question).
                    enabled = !tripActive,
                ) { Text("Withdraw") }
            },
            dismissButton = { TextButton(onClick = { confirmWithdraw = false }) { Text("Cancel") } },
        )
    }
}

private val DateFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

private fun formatDate(ms: Long): String = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(DateFormat)

/** Rows that open an in-app page end in a chevron (proxy review P1-7). */
private val chevron: @Composable () -> Unit = { Icon(KairosIcons.ChevronRight, contentDescription = null) }
