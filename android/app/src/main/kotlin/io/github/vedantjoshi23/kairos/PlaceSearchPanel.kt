package io.github.vedantjoshi23.kairos

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import io.github.vedantjoshi23.kairos.core.designsystem.KairosIcons
import io.github.vedantjoshi23.kairos.core.designsystem.LocalTourTargets
import io.github.vedantjoshi23.kairos.core.designsystem.TourTargets
import io.github.vedantjoshi23.kairos.core.designsystem.motionMs
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.places.api.Place
import io.github.vedantjoshi23.kairos.feature.places.api.PlacesApi
import io.github.vedantjoshi23.kairos.feature.places.api.SearchBoost
import io.github.vedantjoshi23.kairos.feature.places.api.SearchOutcome
import io.github.vedantjoshi23.kairos.feature.places.api.SearchSource
import io.github.vedantjoshi23.kairos.feature.places.domain.ModeRanker
import io.github.vedantjoshi23.kairos.feature.places.domain.PlaceSearch
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import io.github.vedantjoshi23.kairos.feature.trip.ui.TravelModeIconButton

/** The field never grows past this; the results list takes the panel's full width so a tablet does not leave them in a narrow strip (bug 20). */
private val SEARCH_PANEL_MAX = 560.dp

/**
 * The map with the search panel over it (owner request, 2026-12-14): while [open], the panel
 * covers the map and the map's chrome is hidden from TalkBack, so it reads only the panel.
 */
@Composable
fun SearchOverlayHost(
    open: Boolean,
    search: @Composable () -> Unit,
    // The guided tour (FEAT-GUIDED-TOUR): the map's chrome is hidden from TalkBack while it runs, and it draws over everything.
    hideContent: Boolean = false,
    overlay: @Composable () -> Unit = {},
    tourTargets: TourTargets? = null,
    content: @Composable () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().then(if (open || hideContent) Modifier.clearAndSetSemantics { } else Modifier)) {
            CompositionLocalProvider(LocalTourTargets provides tourTargets) { content() }
        }
        AnimatedVisibility(open, enter = fadeIn(tween(motionMs(150))), exit = fadeOut(tween(motionMs(150)))) { search() }
        overlay()
    }
}

/** Status-bar icons over the search panel follow the app theme, not the skin under it. */
@Composable
fun themeBarsLight(): Boolean = MaterialTheme.colorScheme.surface.luminance() >= 0.5f

/**
 * Place search at the top (FEAT-PLACE-SEARCH §3; owner request 2026-12-14): the field opens where
 * the search bar was, under the status bar, with the results listed top-down beneath it and the
 * keyboard below them (the panel stops at the keyboard, so no result is hidden behind it).
 * Typeahead debounced to 300 ms and 3 characters, the bias from [bias] (the viewport centre, else
 * the last held fix) coarsened inside BC6, results with the provider's attribution (R11), and the
 * offline notice when the gateway can't be reached. Back, the arrow or system back, closes it.
 * [modeButton] is the commute mode inside the field; the gateway's boost query for the mode
 * joins the results (M3; ADR-0014).
 */
@Composable
fun PlaceSearchPanel(
    places: PlacesApi,
    placeholder: String,
    bias: () -> LatLng?,
    boost: SearchBoost,
    walkFrom: () -> LatLng?,
    onPick: (Place) -> Unit,
    onClose: () -> Unit,
    modeButton: @Composable () -> Unit = {},
) {
    var query by rememberSaveable { mutableStateOf("") }
    val outcome = rankedOutcome(places, { query }, bias, boost, walkFrom)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val keyboard = LocalSoftwareKeyboardController.current
    BackHandler(onBack = onClose)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().displayCutoutPadding().navigationBarsPadding().imePadding()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        ) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it.take(MAX_QUERY_CHARS) },
                    modifier = Modifier.widthIn(max = SEARCH_PANEL_MAX).fillMaxWidth().focusRequester(focus),
                    singleLine = true,
                    placeholder = { Text(placeholder, maxLines = 1) },
                    shape = MaterialTheme.shapes.extraLarge,
                    leadingIcon = {
                        IconButton(onClick = onClose, modifier = Modifier.semantics { contentDescription = "Close search" }) { Icon(KairosIcons.ArrowBack, null) }
                    },
                    // The mode inside the field (FEAT-COMMUTE-MODE §3; DIV-017), then Clear.
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            modeButton()
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }, modifier = Modifier.semantics { contentDescription = "Clear search" }) { Icon(KairosIcons.Close, null) }
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    // "Search" on the keyboard puts it away, so more results show.
                    keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                )
                SearchBody(query.trim(), outcome, walkFrom() ?: bias(), onPick)
            }
        }
    }
}

/**
 * Typeahead over [query] with the commute mode's [boost] (ADR-0014): each search is sent with the
 * mode it starts under, and an answer that arrives after a mode change is ranked for the new mode
 * on the device. A mode change re-ranks the shown results in place (FEAT-COMMUTE-MODE §7); the
 * query goes out again only when the new mode has a boost query the answer lacks (Rail, Road and
 * Cycle, online).
 */
@Composable
private fun rankedOutcome(places: PlacesApi, query: () -> String, bias: () -> LatLng?, boost: SearchBoost, walkFrom: () -> LatLng?): SearchOutcome? {
    var outcome by remember { mutableStateOf<SearchOutcome?>(null) }
    val currentBias = rememberUpdatedState(bias)
    val currentWalkFrom = rememberUpdatedState(walkFrom)
    val currentBoost = rememberUpdatedState(boost)
    val origin = { currentWalkFrom.value() ?: currentBias.value() }
    LaunchedEffect(places) {
        PlaceSearch.typeahead(snapshotFlow { query() }, { currentBias.value() }, places, { currentBoost.value }, { currentWalkFrom.value() }).collect { o ->
            outcome = o?.let { if (it.boost == currentBoost.value) it else places.rerank(it, currentBoost.value, origin()) }
        }
    }
    LaunchedEffect(boost) {
        val shown = outcome?.takeIf { it.boost != boost } ?: return@LaunchedEffect
        val ranked = places.rerank(shown, boost, origin())
        outcome = ranked
        if (places.needsBoostQuery(ranked)) {
            val fresh = places.search(ranked.query, currentBias.value(), boost, currentWalkFrom.value())
            if (outcome?.query == fresh.query && fresh.source == SearchSource.ONLINE) outcome = fresh
        }
    }
    return outcome
}

/**
 * [PlaceSearchPanel] for the commute [mode] (FEAT-COMMUTE-MODE §3): the mode's placeholder, its
 * boost, and the mode as an icon button inside the field; a change there re-ranks in place.
 */
@Composable
fun ModeSearchPanel(
    places: PlacesApi,
    mode: TravelMode?,
    onModeChange: (TravelMode) -> Unit,
    bias: () -> LatLng?,
    walkFrom: () -> LatLng?,
    onPick: (Place) -> Unit,
    onClose: () -> Unit,
) = PlaceSearchPanel(places, SearchCopy.placeholder(mode), bias, mode.searchBoost(), walkFrom, onPick, onClose) {
    TravelModeIconButton(mode, onModeChange)
}

@Composable
private fun ColumnScope.SearchBody(query: String, outcome: SearchOutcome?, walkFrom: LatLng?, onPick: (Place) -> Unit) {
    val current = outcome?.takeIf { it.query == query }
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val inset = Modifier.padding(horizontal = 4.dp)
    when {
        query.length < PlaceSearch.MIN_CHARS ->
            Text(SEARCH_HINT, style = MaterialTheme.typography.bodySmall, color = quiet, modifier = inset)
        current == null -> Row(inset, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            Text("Searching…", style = MaterialTheme.typography.bodyMedium)
        }
        else -> {
            current.notice?.let { Text(it.text, style = MaterialTheme.typography.bodyMedium, modifier = inset.semantics { liveRegion = LiveRegionMode.Polite }) }
            if (current.results.isEmpty() && current.notice == null) {
                Text("No places found.", style = MaterialTheme.typography.bodyMedium, modifier = inset.semantics { liveRegion = LiveRegionMode.Polite })
            }
            // Takes the height left above the keyboard and scrolls; the attribution stays in view below it.
            LazyColumn(Modifier.weight(1f, fill = false)) {
                val rows = PlaceRows.dedupe(current.results)
                val second = PlaceRows.secondaryLines(rows, walkFrom)
                itemsIndexed(rows) { i, place -> PlaceRow(place, second[i], ModeRanker.label(place, current.boost, walkFrom), current.boost) { onPick(place) } }
            }
            current.attribution?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = quiet, modifier = inset) }
        }
    }
}

/** The hint under an empty field. */
const val SEARCH_HINT = "Type at least 3 letters. Search needs a connection; a long-press on the map always works."

private const val MAX_QUERY_CHARS = 200
