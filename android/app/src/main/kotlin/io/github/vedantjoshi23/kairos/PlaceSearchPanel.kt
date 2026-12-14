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
import androidx.compose.foundation.lazy.items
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
import io.github.vedantjoshi23.kairos.core.designsystem.motionMs
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.places.api.Place
import io.github.vedantjoshi23.kairos.feature.places.api.PlacesApi
import io.github.vedantjoshi23.kairos.feature.places.api.SearchBoost
import io.github.vedantjoshi23.kairos.feature.places.api.SearchOutcome
import io.github.vedantjoshi23.kairos.feature.places.domain.ModeRanker
import io.github.vedantjoshi23.kairos.feature.places.domain.PlaceSearch

/** The field and the results never grow past this, so in landscape search stays a column at the start edge. */
private val SEARCH_PANEL_MAX = 560.dp

/**
 * The map with the search panel over it (owner request, 2026-12-14): while [open], the panel
 * covers the map and the map's chrome is hidden from TalkBack, so it reads only the panel.
 */
@Composable
fun SearchOverlayHost(open: Boolean, search: @Composable () -> Unit, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().then(if (open) Modifier.clearAndSetSemantics { } else Modifier)) { content() }
        AnimatedVisibility(open, enter = fadeIn(tween(motionMs(150))), exit = fadeOut(tween(motionMs(150)))) { search() }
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
    val keyboard = LocalSoftwareKeyboardController.current
    BackHandler(onBack = onClose)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().displayCutoutPadding().navigationBarsPadding().imePadding()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        ) {
            Column(Modifier.widthIn(max = SEARCH_PANEL_MAX).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it.take(MAX_QUERY_CHARS) },
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    singleLine = true,
                    placeholder = { Text(placeholder, maxLines = 1) },
                    shape = MaterialTheme.shapes.extraLarge,
                    leadingIcon = {
                        IconButton(onClick = onClose, modifier = Modifier.semantics { contentDescription = "Close search" }) { Icon(KairosIcons.ArrowBack, null) }
                    },
                    trailingIcon = if (query.isNotEmpty()) {
                        { IconButton(onClick = { query = "" }, modifier = Modifier.semantics { contentDescription = "Clear search" }) { Icon(KairosIcons.Close, null) } }
                    } else {
                        null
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
                items(PlaceRows.dedupe(current.results)) { place -> PlaceRow(place, ModeRanker.label(place, current.boost, walkFrom), current.boost) { onPick(place) } }
            }
            current.attribution?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = quiet, modifier = inset) }
        }
    }
}

/** The hint under an empty field. */
const val SEARCH_HINT = "Type at least 3 letters. Search needs a connection; a long-press on the map always works."

private const val MAX_QUERY_CHARS = 200
