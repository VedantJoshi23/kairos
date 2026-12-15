package io.github.vedantjoshi23.kairos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.vedantjoshi23.kairos.core.designsystem.Brand
import io.github.vedantjoshi23.kairos.core.designsystem.ChromeSurface
import io.github.vedantjoshi23.kairos.core.designsystem.KairosIcons
import io.github.vedantjoshi23.kairos.core.designsystem.tabular
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.map.platform.CameraRequest
import io.github.vedantjoshi23.kairos.feature.map.platform.Overlay
import io.github.vedantjoshi23.kairos.feature.routing.api.GuidanceApi
import io.github.vedantjoshi23.kairos.feature.routing.api.GuidanceBanner
import io.github.vedantjoshi23.kairos.feature.routing.api.GuidancePhase
import io.github.vedantjoshi23.kairos.feature.routing.api.GuidanceState
import io.github.vedantjoshi23.kairos.feature.routing.api.GuidanceStop
import io.github.vedantjoshi23.kairos.feature.routing.api.ManeuverIcon
import io.github.vedantjoshi23.kairos.feature.routing.api.VoiceStatus
import io.github.vedantjoshi23.kairos.feature.routing.domain.GuidanceText
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService

/*
 * Turn-by-turn guidance on screen (slice N2; FEAT-TURN-BY-TURN §3): the maneuver banner under
 * the top bar, "Start guidance" in the trip card, the follow camera and the route line. It is
 * all display: the trip's alarms never read it (Laws 1 and 2). Every control is a 48 dp target
 * with a text label, and the banner's maneuver text is one polite live region, so TalkBack
 * announces each new maneuver once and not every distance tick (Law 14).
 */

/** What the map screen and the trip card need of guidance for this composition. */
@Stable
class GuidanceUi internal constructor(
    val state: GuidanceState,
    internal val hasFix: Boolean,
    internal val mode: TravelMode?,
    private val api: GuidanceApi,
    internal val start: () -> Unit,
    /** The guidance route as a road line, one overlay per point. */
    val overlays: List<Overlay>,
) {
    /** The banner for the map screen's top bar, or null while there is no maneuver to show. */
    val banner: (@Composable () -> Unit)? get() = if (state.banner != null) ({ GuidanceBannerCard(this) }) else null

    /** While guidance is followed its line replaces the trip's own line on the map. */
    val drawsLine: Boolean get() = state.running && state.line.isNotEmpty()

    /** The follow camera for a fix (DOM-MAP v1.1.0 follow mode), or null when guidance is not following a route. */
    fun follow(at: LatLng): CameraRequest? {
        val s = api.guidance.value
        val heading = s.headingDeg
        return if (s.running && s.banner != null && heading != null) CameraRequest.Follow(at.lat, at.lon, heading.toDouble(), FOLLOW_ZOOM) else null
    }

    internal fun stop() = api.stopGuidance()

    internal fun nextStop() = api.nextStop()

    internal fun toggleVoice() = api.setVoice(state.voice == VoiceStatus.MUTED)

    private companion object {
        const val FOLLOW_ZOOM = 16.0
    }
}

/**
 * Guidance for the running [trip]: it follows the trip's stops (a stop done or removed moves it
 * on) and its mode (Rail stops it). "Start guidance" needs a fix and the v1.1.0 disclosure
 * ([consent]); it is never started by anything but that tap (Law 3).
 */
@Composable
fun rememberGuidanceUi(api: GuidanceApi, trip: TripService.Companion.Status?, me: LatLng?, consent: RouteConsent): GuidanceUi {
    val state by api.guidance.collectAsState()
    val stops = remember(trip) { trip?.let { activeTripPathStops(it) }.orEmpty().map { GuidanceStop(it.position, it.name) } }
    val mode = trip?.mode
    LaunchedEffect(stops) { api.updateStops(stops) }
    LaunchedEffect(mode) { mode?.let { api.changeMode(it.routeMode()) } }
    val overlays = remember(state.line) { state.line.mapIndexed { i, p -> Overlay("path-$i", Overlay.Kind.ROAD_PATH, p.lat, p.lon, "") } }
    val start: () -> Unit = {
        val profile = mode?.routeMode()
        when {
            consent.allowed != true -> consent.ask()
            me != null && profile != null && stops.isNotEmpty() -> api.startGuidance(me, stops, profile)
            else -> Unit
        }
    }
    return GuidanceUi(state, me != null, mode, api, start, overlays)
}

/** Under this height (a phone in landscape) the banner drops its second and third lines so the trip card keeps its room. */
private const val COMPACT_HEIGHT_DP = 480

/** The maneuver banner (FEAT-TURN-BY-TURN §3): arrow, distance, instruction, and the controls. Shown only while a maneuver is. */
@Composable
fun GuidanceBannerCard(ui: GuidanceUi) {
    val s = ui.state
    val b = s.banner ?: return
    val compact = LocalConfiguration.current.screenHeightDp < COMPACT_HEIGHT_DP
    ChromeSurface(shape = MaterialTheme.shapes.large, border = Brand.Amber, borderWidth = 1.5.dp, modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp)) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ManeuverArrow(b.icon)
                Column(Modifier.weight(1f)) {
                    // Never truncated: it may wrap at 200% font, and it is not part of the live region.
                    Text(b.distanceText, style = MaterialTheme.typography.titleLarge.tabular)
                    ManeuverText(b, compact)
                }
            }
            s.notice?.let { NoticeLine(it) }
            ControlRow(ui, b)
            CreditRow(s)
        }
    }
}

@Composable
private fun ManeuverArrow(icon: ManeuverIcon) {
    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
        if (icon.arrival) {
            Icon(KairosIcons.LocationOn, null, Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
        } else {
            Icon(KairosIcons.Navigation, null, Modifier.size(36.dp).rotate(icon.turnDegrees.toFloat()), tint = MaterialTheme.colorScheme.primary)
        }
    }
}

/** One polite live region: TalkBack announces it when the maneuver changes, and the distance above it never is. */
@Composable
private fun ManeuverText(b: GuidanceBanner, compact: Boolean) {
    Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
        Text(b.primary, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (!compact) {
            b.secondary?.let { Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis) }
            b.then?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        }
    }
}

@Composable
private fun NoticeLine(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun ControlRow(ui: GuidanceUi, b: GuidanceBanner) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (ui.state.voice == VoiceStatus.UNAVAILABLE) {
            Text("Voice unavailable", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
        } else {
            val muted = ui.state.voice == VoiceStatus.MUTED
            TextButton(onClick = ui::toggleVoice, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                Text(if (muted) "Unmute guidance voice" else "Mute guidance voice", style = MaterialTheme.typography.labelLarge)
            }
        }
        if (b.canSkipStop && ui.state.phase == GuidancePhase.ARRIVED) {
            TextButton(onClick = ui::nextStop, modifier = Modifier.heightIn(min = 48.dp)) { Text("Next stop", style = MaterialTheme.typography.labelLarge) }
        }
        TextButton(onClick = ui::stop, modifier = Modifier.heightIn(min = 48.dp)) { Text("Stop guidance", style = MaterialTheme.typography.labelLarge) }
    }
}

/** The router's credit and the "fix the map" link, while its route is followed (R11). */
@Composable
private fun CreditRow(s: GuidanceState) {
    val links = LocalUriHandler.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(s.attribution.orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, modifier = Modifier.weight(1f).padding(start = 12.dp))
        s.fixTheMapUrl?.let { url ->
            TextButton(onClick = { runCatching { links.openUri(url) } }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Fix the map", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/** "Start guidance" in the expanded trip card, with what is happening or why guidance is not on. Never shown on Rail (FEAT-TURN-BY-TURN §3). */
@Composable
fun GuidanceCardSection(ui: GuidanceUi) {
    val s = ui.state
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when {
            ui.mode == TravelMode.RAIL -> Text(GuidanceText.RAIL, style = MaterialTheme.typography.bodySmall)
            s.phase == GuidancePhase.STARTING -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(12.dp))
                Text("Finding a route…", style = MaterialTheme.typography.bodyMedium)
            }
            s.running -> TextButton(onClick = ui::stop, modifier = Modifier.heightIn(min = 48.dp)) { Text("Stop guidance") }
            else -> StartControls(ui)
        }
    }
}

@Composable
private fun StartControls(ui: GuidanceUi) {
    val s = ui.state
    s.notice?.let { Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
    Button(onClick = ui.start, enabled = ui.hasFix, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Icon(KairosIcons.Navigation, null, Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        val label = when {
            s.canRestart -> "Restart guidance"
            s.phase == GuidancePhase.FAILED -> "Try again"
            else -> "Start guidance"
        }
        Text(label)
    }
    if (!ui.hasFix) Text("Waiting for your location…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
