package io.github.vedantjoshi23.kairos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.vedantjoshi23.kairos.core.designsystem.KairosIcons
import io.github.vedantjoshi23.kairos.core.designsystem.tabular
import io.github.vedantjoshi23.kairos.core.kernel.Geo
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.map.platform.CameraRequest
import io.github.vedantjoshi23.kairos.feature.map.platform.DEFAULT_LAT
import io.github.vedantjoshi23.kairos.feature.map.platform.DEFAULT_LON
import io.github.vedantjoshi23.kairos.feature.map.platform.Overlay
import io.github.vedantjoshi23.kairos.feature.places.api.SearchBoost
import io.github.vedantjoshi23.kairos.feature.routing.api.MultiRoute
import io.github.vedantjoshi23.kairos.feature.routing.api.PreviewUnavailable
import io.github.vedantjoshi23.kairos.feature.routing.api.RouteMode
import io.github.vedantjoshi23.kairos.feature.routing.api.RoutePreview
import io.github.vedantjoshi23.kairos.feature.routing.api.RoutingApi
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/*
 * Place search and the single-leg route preview in the composition root (slice 3;
 * FEAT-PLACE-SEARCH v1.0.1, FEAT-ROUTE-PREVIEW v1.0.1 with the v1.2.0 profiles). Both reach the
 * gateway through their BC's api; a picked place becomes the dropped pin, and 'Wake me' arms it
 * through the existing arm form (via app/). Neither ever feeds the alarm trigger (Law 2).
 */

/** The route preview on the pin card. */
sealed interface RouteState {
    data object Idle : RouteState

    data object Loading : RouteState

    data class Shown(val preview: RoutePreview) : RouteState
}

/** The texts of a preview, shared by the card and its tests. */
object RouteText {
    /** "12 min", "1 h 5 min": a router estimate, never an alarm promise (Law 2). */
    fun duration(seconds: Double): String {
        val minutes = (seconds / 60.0).roundToInt().coerceAtLeast(1)
        return if (minutes < 60) "$minutes min" else "${minutes / 60} h ${minutes % 60} min"
    }

    /** The headline: distance, and the duration only for a road route. Null when no route is shown. */
    fun headline(preview: RoutePreview): String? = when (preview) {
        is RoutePreview.Road -> "${formatDistance(preview.distanceM)} · ${duration(preview.durationS)}"
        is RoutePreview.Straight -> "${formatDistance(preview.distanceM)} in a straight line"
        is RoutePreview.Unavailable -> null
    }

    /**
     * The headline on the pin card (B2): the card already shows the straight-line distance, so a
     * straight preview (Rail) adds only its label.
     */
    fun cardHeadline(preview: RoutePreview): String? = if (preview is RoutePreview.Straight) null else headline(preview)

    /** True when the shown preview follows the roads. */
    fun isRoad(state: RouteState): Boolean = (state as? RouteState.Shown)?.preview is RoutePreview.Road

    /** The points to draw: the road line or Rail's straight line; nothing when unavailable. */
    fun line(state: RouteState): List<LatLng> = ((state as? RouteState.Shown)?.preview).let { p ->
        when (p) {
            is RoutePreview.Road -> p.points
            is RoutePreview.Straight -> p.points
            else -> emptyList()
        }
    }
}

/**
 * Runs one preview (FEAT-ROUTE-PREVIEW §3) and reports it, unless the pin moved meanwhile. A
 * drawn line fits the camera to its two ends.
 */
class RouteRunner(
    private val scope: CoroutineScope,
    private val routing: RoutingApi,
    private val isCurrent: (LatLng) -> Boolean,
    private val onState: (RouteState) -> Unit,
    private val onFit: (CameraRequest) -> Unit,
) {
    /** Bumped by every run and reset: an answer for an older request is dropped (B1). */
    private var generation = 0

    /** Drops any preview in flight: the mode or the pin changed (B1). */
    fun reset() {
        from = null
        generation++
        onState(RouteState.Idle)
    }

    /** Where the shown or pending preview starts; null when there is none. */
    private var from: LatLng? = null

    /** The fix moved: a preview drawn from further back than [PathOrigin.REANCHOR_M] no longer starts at "You", so it is dropped (bug 7). */
    fun movedTo(now: LatLng?) {
        val start = from ?: return
        if (now != null && Geo.distanceMeters(start, now) > PathOrigin.REANCHOR_M) {
            from = null
            reset()
        }
    }

    fun run(from: LatLng, to: LatLng, mode: RouteMode) {
        this.from = from
        val mine = ++generation
        onState(RouteState.Loading)
        scope.launch {
            val shown = RouteState.Shown(routing.preview(from, to, mode))
            if (mine == generation && isCurrent(to)) {
                onState(shown)
                if (RouteText.line(shown).isNotEmpty()) onFit(CameraRequest.Fit(listOf(from.lat to from.lon, to.lat to to.lon)))
            }
        }
    }
}

/**
 * The line on the map: the previewed route when there is one, else the trip or errand line, in
 * order. Road geometry is drawn solid (ROAD_PATH), a straight line dashed (PATH).
 */
fun lineOverlays(routeLine: List<LatLng>, errandRoute: MultiRoute?, routeIsRoad: Boolean = false): List<Overlay> = when {
    routeLine.isNotEmpty() -> routeLine.mapIndexed { i, p -> Overlay("route-$i", if (routeIsRoad) Overlay.Kind.ROAD_PATH else Overlay.Kind.PATH, p.lat, p.lon, "") }
    else -> pathOverlays(errandRoute)
}

/**
 * The search bias (FEAT-PLACE-SEARCH §2): the viewport centre once the user has moved the map,
 * else the held fix. The map opens on a country-wide view, and that centre says nothing about
 * where the user is, so it is not a bias (bug 9). With neither, no bias. The gateway coarsens
 * it before it leaves the module (Law 5).
 */
fun searchBias(viewportCentre: LatLng?, me: LatLng?): LatLng? {
    val moved = viewportCentre?.takeUnless { Geo.distanceMeters(it, LatLng(DEFAULT_LAT, DEFAULT_LON)) < DEFAULT_CAMERA_EPSILON_M }
    return moved ?: me
}

private const val DEFAULT_CAMERA_EPSILON_M = 2_000.0

/**
 * The commute mode as BC6's search boost (FEAT-COMMUTE-MODE §2: the mapping lives in app/).
 * Before a mode is chosen, search is not boosted.
 */
fun TravelMode?.searchBoost(): SearchBoost = when (this) {
    TravelMode.RAIL -> SearchBoost.RAIL
    TravelMode.ROAD -> SearchBoost.ROAD
    TravelMode.CYCLE -> SearchBoost.CYCLE
    TravelMode.WALK -> SearchBoost.WALK
    null -> SearchBoost.NONE
}

/**
 * The route preview on the pin card (FEAT-ROUTE-PREVIEW §3): a button until asked, then the
 * distance and the router's estimate, labelled, with the provider's attribution and the FOSSGIS
 * "fix the map" link; Rail shows the straight line; offline or failing it says unavailable, and
 * 'Wake me' stays on the card.
 */
@Composable
fun RoutePreviewSection(state: RouteState, onPreview: () -> Unit) {
    when (state) {
        RouteState.Idle -> OutlinedButton(onClick = onPreview, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(bottom = 8.dp), shape = MaterialTheme.shapes.large) {
            Icon(KairosIcons.Navigation, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Preview route", style = MaterialTheme.typography.labelLarge)
        }
        RouteState.Loading -> Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            Text("Finding a route…", style = MaterialTheme.typography.bodyMedium)
        }
        is RouteState.Shown -> ShownPreview(state.preview, onPreview)
    }
}

@Composable
private fun ShownPreview(preview: RoutePreview, onRetry: () -> Unit) {
    val uri = LocalUriHandler.current
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.padding(bottom = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        RouteText.cardHeadline(preview)?.let { Text(it, style = MaterialTheme.typography.titleMedium.tabular) }
        Text(preview.label, style = MaterialTheme.typography.bodyMedium, color = quiet)
        if (preview is RoutePreview.Road) {
            Text(preview.attribution, style = MaterialTheme.typography.labelSmall, color = quiet)
            preview.fixTheMapUrl?.let { link ->
                TextButton(onClick = { runCatching { uri.openUri(link) } }, modifier = Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(0.dp)) { Text("Improve the map") }
            }
        }
        if (preview is RoutePreview.Unavailable && preview.reason != PreviewUnavailable.NO_ROUTE) {
            TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(0.dp)) { Text("Try again") }
        }
    }
}
