package io.github.vedantjoshi23.kairos

import android.content.res.Configuration
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.vedantjoshi23.kairos.core.designsystem.ChromeSurface
import io.github.vedantjoshi23.kairos.core.designsystem.KairosIcons
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode

/** The search bar's words (FEAT-COMMUTE-MODE §3: the placeholder follows the mode). */
object SearchCopy {
    fun placeholder(mode: TravelMode?): String = when (mode) {
        TravelMode.RAIL -> "Search stations and places"
        TravelMode.ROAD -> "Search stops and places"
        TravelMode.CYCLE, TravelMode.WALK, null -> "Search places"
    }

    /**
     * The words shown on the bar: the full ones when they fit, else "Search" (the bar has given
     * way to the map style pill). TalkBack always reads the full ones. Search works during a
     * trip too (slice S1): a result picked then is offered as a stop of the running trip.
     */
    fun shown(mode: TravelMode?, fullFits: Boolean): String = if (fullFits) placeholder(mode) else "Search"
}

/**
 * The persistent search bar at the top of the map (layout rework, owner request 2026-12-14):
 * 48 dp, full shape, the search icon and the mode's placeholder (short words when the map style
 * pill leaves it narrow). A tap opens the search panel with its field in the same place, at the
 * top (PlaceSearchPanel). It works the same during a trip (slice S1), where a picked result
 * opens the trip's place card ("Add as stop").
 */
@Composable
fun MapSearchBar(mode: TravelMode?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val text = SearchCopy.placeholder(mode)
    val tint = MaterialTheme.colorScheme.onSurfaceVariant
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.bodyLarge
    val chrome = with(LocalDensity.current) { 64.dp.roundToPx() } // padding, icon and gap
    BoxWithConstraints(modifier) {
        val fits = measurer.measure(text, style, maxLines = 1).size.width <= constraints.maxWidth - chrome
        val shown = SearchCopy.shown(mode, fits)
        ChromeSurface(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics {
                contentDescription = text
                role = Role.Button
            },
        ) {
            Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp).clearAndSetSemantics { }, verticalAlignment = Alignment.CenterVertically) {
                Icon(KairosIcons.Search, null, Modifier.size(20.dp), tint = tint)
                Spacer(Modifier.width(12.dp))
                Text(shown, style = style, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * Bottom sheets in landscape are width-capped (layout rework): at most 480 dp, centred, so a
 * form never spans a wide screen. In portrait it is 560 dp, the width of the home map's bottom slot.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun sheetMaxWidth(): Dp =
    if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE) LANDSCAPE_SHEET_MAX else PORTRAIT_SHEET_MAX

private val LANDSCAPE_SHEET_MAX = 480.dp

/** The same width as the home map's bottom slot, so the pin card and the sheets line up on a tablet. */
private val PORTRAIT_SHEET_MAX = io.github.vedantjoshi23.kairos.feature.map.ui.SHEET_MAX_WIDTH_DP.dp
