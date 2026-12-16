package io.github.vedantjoshi23.kairos.feature.location.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.vedantjoshi23.kairos.core.designsystem.BrandRing
import io.github.vedantjoshi23.kairos.core.designsystem.KairosIcons

/**
 * Prominent disclosure, a full-screen route shown before any system location prompt
 * (R6; STD-COMPLIANCE rule 2; FEAT-LOCATION-CONSENT §3; UX-BRIEF §3.8). It says
 * "location", names every location feature and states trip-time collection.
 * System back means "Not now". The v1.0.0 copy was reviewed against KC-092 by the owner
 * proxy. The v1.1.0 wording (DisclosureVersion.ROUTES; slice R1) adds errand routes and
 * order and turn-by-turn guidance, which send positions through Kairos's server to the routing
 * provider transiently, as FEAT-LOCATION-CONSENT v1.1.0 §3 requires; the owner proxy approved it
 * with wording edits (KC-242). The Parking and Exploration map lines are not shown: neither feature
 * is built, and a disclosure must not name a collection the app does not make (DIV-021). Whichever
 * of them is built later gets its line back with a new [DisclosureVersion] before its first use.
 */
@Composable
fun DisclosureScreen(onAccept: () -> Unit, onDecline: () -> Unit) {
    BackHandler(onBack = onDecline)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
                    .padding(top = 32.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                BrandRing(size = 96.dp)
                Text(
                    "Kairos uses your location",
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.semantics { heading() },
                )
                Text("Kairos collects location data for these features:", style = MaterialTheme.typography.bodyLarge)
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    FeatureRow(KairosIcons.Alarm, "Arrival alarms", ", to wake you when you're near your destination.")
                    FeatureRow(KairosIcons.MyLocation, "Locate me", ", to show where you are on the map.")
                    FeatureRow(
                        KairosIcons.Navigation,
                        "Road routes and turn-by-turn guidance",
                        ", to draw routes along the roads, suggest an order for your errand stops and guide you. When you plan " +
                            "or follow a route, your position and your stops are sent through Kairos's server to an OpenStreetMap " +
                            "routing service, only to answer that request. Kairos doesn't store them with anything that identifies you.",
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(KairosIcons.Info, contentDescription = null, modifier = Modifier.size(24.dp))
                        Text(
                            "During a trip you start, Kairos collects location even when the app is closed or not in use, " +
                                "until the trip ends. It never collects location in the background otherwise.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                Text(
                    "Your location history stays on this device. You can withdraw this consent at any time in Settings › Privacy.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // Sticky actions: they never scroll off, even at 200% font (Law 14).
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Button(onClick = onAccept, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Text("Continue", style = MaterialTheme.typography.labelLarge)
                }
                TextButton(onClick = onDecline, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("Not now", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun FeatureRow(icon: ImageVector, name: String, rest: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(name) }
                append(rest)
            },
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
    }
}
