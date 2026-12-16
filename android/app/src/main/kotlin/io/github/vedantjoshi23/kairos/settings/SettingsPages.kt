@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.vedantjoshi23.kairos.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.vedantjoshi23.kairos.CrashGuard
import io.github.vedantjoshi23.kairos.core.designsystem.KairosIcons
import io.github.vedantjoshi23.kairos.feature.map.ui.SkinPickerGrid
import kotlinx.coroutines.launch

// ---------------------------------------------------------------- Map style

/** `settings/style`: the §3.3 skin grid, full screen. Skin switches are never animated. */
@Composable
internal fun MapStyleScreen(deps: SettingsDeps, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val skinFlow = remember(deps) { deps.settings.skin(deps.defaultSkin) }
    val skinId by skinFlow.collectAsState(initial = deps.defaultSkin)
    // SkinPickerGrid is a plain (non-lazy) Column, so the page scrolls it.
    SettingsScaffold(title = "Map style", onBack = onBack) {
        SkinPickerGrid(
            skins = deps.catalog,
            selectedId = skinId,
            onSelect = { id -> scope.launch { deps.settings.setSkin(id) } },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Spacer(Modifier.height(24.dp))
    }
}

// ---------------------------------------------------------------- Credits

private class Credit(val text: String, val url: String?)

/** Attributions and credits (STD-COMPLIANCE rule 6; Law 11; UX-BRIEF §3.9). Do not shorten this list. */
private val Credits = listOf(
    Credit("Map data © OpenStreetMap contributors, ODbL", "https://www.openstreetmap.org/copyright"),
    Credit("Tiles by OpenFreeMap", "https://openfreemap.org"),
    Credit("Place search by Photon (komoot), using OpenStreetMap data", "https://photon.komoot.io"),
    Credit("Routes and guidance by the OSRM and Valhalla routing servers run by FOSSGIS e.V.", "https://routing.openstreetmap.de/about.html"),
    Credit("Schema by OpenMapTiles", "https://openmaptiles.org"),
    Credit("Terrain: Terrain Tiles (Mapzen / AWS Open Data) and their providers", "https://registry.opendata.aws/terrain-tiles/"),
    Credit("Concept inspired by MapShifter", null),
    Credit("Fonts: Inter and Space Grotesk, SIL Open Font License 1.1", "https://openfontlicense.org"),
    Credit("Icons: Material Symbols, Apache License 2.0", "https://www.apache.org/licenses/LICENSE-2.0"),
    Credit("Alarm tones: original Kairos tones, synthesised for this app (Apache License 2.0)", null),
)

/** `settings/about`: map data and credits. */
@Composable
internal fun CreditsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = rememberSnackbar()
    SettingsScaffold(title = "Map data and credits", onBack = onBack, snackbar = snackbar) {
        Credits.forEach { credit ->
            val url = credit.url
            SettingRow(
                headline = credit.text,
                trailing = if (url == null) null else slot { Icon(KairosIcons.OpenInNew, contentDescription = null) },
                modifier = if (url == null) {
                    Modifier
                } else {
                    Modifier.clickable(onClickLabel = "Open link") {
                        if (!openUrl(context, url)) scope.launch { snackbar.showSnackbar("No app can open this link") }
                    }
                },
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

// ---------------------------------------------------------------- Licences

private class Library(val name: String, val coordinates: String, val licence: String, val url: String)

private const val APACHE = "Apache License 2.0"
private const val APACHE_URL = "https://www.apache.org/licenses/LICENSE-2.0"

/**
 * Every runtime dependency declared in gradle/libs.versions.toml, plus the bundled fonts and
 * icons. Static (no AboutLibraries plugin); update it when a runtime dependency changes.
 */
private val Libraries = listOf(
    Library("Kotlin standard library", "org.jetbrains.kotlin:kotlin-stdlib 2.0.21", APACHE, APACHE_URL),
    Library("kotlinx.coroutines", "org.jetbrains.kotlinx:kotlinx-coroutines-core, -android 1.9.0", APACHE, APACHE_URL),
    Library("kotlinx.serialization", "org.jetbrains.kotlinx:kotlinx-serialization-json, -protobuf 1.7.3", APACHE, APACHE_URL),
    Library("AndroidX Core KTX", "androidx.core:core-ktx 1.15.0", APACHE, APACHE_URL),
    Library("AndroidX Core SplashScreen", "androidx.core:core-splashscreen 1.0.1", APACHE, APACHE_URL),
    Library("AndroidX Activity Compose", "androidx.activity:activity-compose 1.9.3", APACHE, APACHE_URL),
    Library("AndroidX Lifecycle", "androidx.lifecycle:lifecycle-runtime-ktx, lifecycle-service 2.8.7", APACHE, APACHE_URL),
    Library("AndroidX DataStore", "androidx.datastore:datastore, datastore-preferences 1.1.1", APACHE, APACHE_URL),
    Library("AndroidX Room", "androidx.room:room-runtime, room-ktx 2.6.1", APACHE, APACHE_URL),
    Library("AndroidX Navigation Compose", "androidx.navigation:navigation-compose 2.8.5", APACHE, APACHE_URL),
    Library("Jetpack Compose UI and Material 3", "androidx.compose:compose-bom 2024.12.01", APACHE, APACHE_URL),
    Library("Dagger Hilt", "com.google.dagger:hilt-android 2.52", APACHE, APACHE_URL),
    Library(
        "Google Play services Location",
        "com.google.android.gms:play-services-location 21.3.0",
        "Android Software Development Kit License",
        "https://developer.android.com/studio/terms",
    ),
    Library(
        "MapLibre Native for Android",
        "org.maplibre.gl:android-sdk 11.8.8",
        "BSD 2-Clause License",
        "https://github.com/maplibre/maplibre-native/blob/main/LICENSE.md",
    ),
    Library("Inter (font)", "rsms/inter", "SIL Open Font License 1.1", "https://openfontlicense.org"),
    Library("Space Grotesk (font)", "floriankarsten/space-grotesk", "SIL Open Font License 1.1", "https://openfontlicense.org"),
    Library("Material Symbols (icons)", "google/material-design-icons", APACHE, APACHE_URL),
)

/** `settings/licences`: open-source licences. */
@Composable
internal fun LicencesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = rememberSnackbar()
    SettingsScaffold(title = "Open-source licences", onBack = onBack, snackbar = snackbar) {
        Libraries.forEach { lib ->
            SettingRow(
                headline = lib.name,
                supporting = "${lib.licence}\n${lib.coordinates}",
                trailing = { Icon(KairosIcons.OpenInNew, contentDescription = null) },
                modifier = Modifier.clickable(onClickLabel = "Open licence") {
                    if (!openUrl(context, lib.url)) scope.launch { snackbar.showSnackbar("No app can open this link") }
                },
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

// ---------------------------------------------------------------- Crash reports

/**
 * `settings/crash`: the saved report in monospace with Copy, Share and Delete. It shows only
 * what CrashGuard records: no location or personal data (Law 8).
 */
@Composable
internal fun CrashReportsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val snackbar = rememberSnackbar()
    var report by remember { mutableStateOf(CrashGuard.lastCrash(context)) }
    val current = report
    SettingsScaffold(
        title = "Crash reports",
        onBack = onBack,
        snackbar = snackbar,
        bottomBar = {
            if (current != null) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                    Row(
                        Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 8.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        ActionButton(KairosIcons.ContentCopy, "Copy", Modifier.weight(1f)) {
                            clipboard.setText(AnnotatedString(current))
                            scope.launch { snackbar.showSnackbar("Report copied") }
                        }
                        ActionButton(KairosIcons.Share, "Share", Modifier.weight(1f)) {
                            shareText(context, current, "Share crash report")
                        }
                        ActionButton(KairosIcons.Delete, "Delete", Modifier.weight(1f)) {
                            CrashGuard.clear(context)
                            report = null
                            scope.launch { snackbar.showSnackbar("Report deleted") }
                        }
                    }
                }
            }
        },
    ) {
        if (current == null) {
            Column(
                Modifier.fillMaxWidth().padding(24.dp).padding(top = 48.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Icon(
                    KairosIcons.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(64.dp),
                )
                Text("No crash reports", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            }
        } else {
            Text(
                "The report contains no location or personal data.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                current,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                softWrap = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(16.dp),
            )
        }
    }
}

@Composable
private fun ActionButton(icon: ImageVector, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = modifier.heightIn(min = 48.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(8.dp))
        Text(label)
    }
}

/**
 * Content of the crash bottom sheet shown at launch after a recorded crash (UX-BRIEF §3.10).
 * The integrator hosts it in a ModalBottomSheet; dismissing keeps the report under
 * Settings › Crash reports (never silent, KC-175).
 */
@Composable
fun CrashReportSheetContent(report: String, onShare: () -> Unit, onView: () -> Unit, onDismiss: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            KairosIcons.BugReport,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(32.dp),
        )
        Text(
            "Kairos closed unexpectedly last time",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            "The report contains no location or personal data.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // First line only (app version, Android version, device): a hint of what is inside.
        report.lineSequence().firstOrNull()?.takeIf { it.isNotBlank() }?.let { first ->
            Text(
                first,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(4.dp))
        Button(onClick = onShare, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Share report") }
        OutlinedButton(onClick = onView, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("View") }
        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Dismiss") }
    }
}
