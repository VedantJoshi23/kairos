package io.github.vedantjoshi23.kairos

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.vedantjoshi23.kairos.core.designsystem.ChromeSurface
import io.github.vedantjoshi23.kairos.core.designsystem.KairosIcons
import io.github.vedantjoshi23.kairos.core.designsystem.tabular
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.map.platform.CameraRequest
import io.github.vedantjoshi23.kairos.feature.map.platform.Overlay
import io.github.vedantjoshi23.kairos.feature.places.api.Place
import io.github.vedantjoshi23.kairos.feature.places.api.PlacesApi
import io.github.vedantjoshi23.kairos.feature.places.api.SearchBoost
import io.github.vedantjoshi23.kairos.feature.places.api.SearchOutcome
import io.github.vedantjoshi23.kairos.feature.places.domain.ModeRanker
import io.github.vedantjoshi23.kairos.feature.places.domain.PlaceSearch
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
    fun run(from: LatLng, to: LatLng, mode: RouteMode) {
        onState(RouteState.Loading)
        scope.launch {
            val shown = RouteState.Shown(routing.preview(from, to, mode))
            if (isCurrent(to)) {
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

/** The search button in the map's top row (48 dp, labelled for TalkBack). */
@Composable
fun SearchButton(onClick: () -> Unit) {
    ChromeSurface(onClick = onClick, modifier = Modifier.size(48.dp).semantics { contentDescription = "Search places" }) {
        Box(contentAlignment = Alignment.Center) { Icon(KairosIcons.Search, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurface) }
    }
}

/**
 * Place search (FEAT-PLACE-SEARCH §3): typeahead debounced to 300 ms and 3 characters, the bias
 * from [bias] (the viewport centre, else the last held fix) coarsened inside BC6, results with
 * the provider's attribution (R11), and the offline notice when the gateway can't be reached.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaceSearchSheet(
    places: PlacesApi,
    bias: () -> LatLng?,
    boost: SearchBoost,
    walkFrom: () -> LatLng?,
    onPick: (Place) -> Unit,
    onDismiss: () -> Unit,
    sheetBars: @Composable () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var outcome by remember { mutableStateOf<SearchOutcome?>(null) }
    val currentBias = rememberUpdatedState(bias)
    val currentWalkFrom = rememberUpdatedState(walkFrom)
    // ADR-0014: the commute mode re-ranks results; a new mode starts a fresh typeahead.
    LaunchedEffect(places, boost) {
        PlaceSearch.typeahead(snapshotFlow { query }, { currentBias.value() }, places, { boost }, { currentWalkFrom.value() }).collect { outcome = it }
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(top = 24.dp),
    ) {
        sheetBars()
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp).imePadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it.take(MAX_QUERY_CHARS) },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                singleLine = true,
                label = { Text("Search places") },
                leadingIcon = { Icon(KairosIcons.Search, null) },
                trailingIcon = if (query.isNotEmpty()) {
                    { IconButton(onClick = { query = "" }, modifier = Modifier.semantics { contentDescription = "Clear search" }) { Icon(KairosIcons.Close, null) } }
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            )
            SearchBody(query.trim(), outcome, walkFrom() ?: bias(), onPick)
        }
    }
}

@Composable
private fun SearchBody(query: String, outcome: SearchOutcome?, walkFrom: LatLng?, onPick: (Place) -> Unit) {
    val current = outcome?.takeIf { it.query == query }
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    when {
        query.length < PlaceSearch.MIN_CHARS ->
            Text("Type at least 3 letters. Search needs a connection; a long-press on the map always works.", style = MaterialTheme.typography.bodySmall, color = quiet)
        current == null -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            Text("Searching…", style = MaterialTheme.typography.bodyMedium)
        }
        else -> {
            current.notice?.let { Text(it.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
            if (current.results.isEmpty() && current.notice == null) {
                Text("No places found.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(current.results) { place -> PlaceRow(place, ModeRanker.label(place, current.boost, walkFrom), current.boost) { onPick(place) } }
            }
            current.attribution?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = quiet) }
        }
    }
}

/**
 * One result. A row the commute mode boosts carries the mode's icon, labelled for TalkBack with
 * what the place is, e.g. "Railway station" (FEAT-PLACE-SEARCH v1.1.0 §3).
 */
@Composable
private fun PlaceRow(place: Place, boostLabel: String?, boost: SearchBoost, onClick: () -> Unit) {
    val detail = place.detail
    ListItem(
        headlineContent = { Text(place.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = if (detail != null) {
            { Text(detail, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        } else {
            null
        },
        leadingContent = { Icon(KairosIcons.Map, null) },
        trailingContent = boostLabel?.let { label ->
            { Icon(boostIcon(boost), contentDescription = label, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary) }
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClickLabel = "Show on the map", onClick = onClick),
    )
}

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

private fun boostIcon(boost: SearchBoost): ImageVector = when (boost) {
    SearchBoost.RAIL -> KairosIcons.Train
    SearchBoost.ROAD -> KairosIcons.DirectionsCar
    SearchBoost.CYCLE -> KairosIcons.DirectionsBike
    SearchBoost.WALK, SearchBoost.NONE -> KairosIcons.DirectionsWalk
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
        RouteText.headline(preview)?.let { Text(it, style = MaterialTheme.typography.titleMedium.tabular) }
        Text(preview.label, style = MaterialTheme.typography.bodyMedium, color = quiet)
        if (preview is RoutePreview.Road) {
            Text(preview.attribution, style = MaterialTheme.typography.labelSmall, color = quiet)
            preview.fixTheMapUrl?.let { link ->
                TextButton(onClick = { runCatching { uri.openUri(link) } }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Improve the map") }
            }
        }
        if (preview is RoutePreview.Unavailable && preview.reason != PreviewUnavailable.NO_ROUTE) {
            TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) { Text("Try again") }
        }
    }
}

private const val MAX_QUERY_CHARS = 200
