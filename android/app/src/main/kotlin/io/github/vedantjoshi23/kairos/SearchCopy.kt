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
import androidx.compose.material3.BottomSheetDefaults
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
import androidx.compose.ui.semantics.disabled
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

    /** During a trip search is off (S1, "search stops mid-trip", is not built); a long-press adds a stop. */
    const val DURING_TRIP = "Search is off during a trip"

    /**
     * The words shown on the bar: the full ones when they fit, else short ones (the bar has given
     * way to the map style pill). TalkBack always reads the full ones.
     */
    fun shown(mode: TravelMode?, enabled: Boolean, fullFits: Boolean): String = when {
        fullFits -> if (enabled) placeholder(mode) else DURING_TRIP
        enabled -> "Search"
        else -> "Search is off"
    }
}

/**
 * The persistent search bar at the top of the map (layout rework, owner request 2026-12-14):
 * 48 dp, full shape, the search icon and the mode's placeholder (short words when the map style
 * pill leaves it narrow). A tap opens the search panel with its field in the same place, at the
 * top (PlaceSearchPanel). During a trip it stays in place, disabled, so nothing jumps (search
 * mid-trip is not built).
 */
@Composable
fun MapSearchBar(mode: TravelMode?, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val text = if (enabled) SearchCopy.placeholder(mode) else SearchCopy.DURING_TRIP
    val tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.6f)
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.bodyLarge
    val chrome = with(LocalDensity.current) { 64.dp.roundToPx() } // padding, icon and gap
    BoxWithConstraints(modifier) {
        val fits = measurer.measure(text, style, maxLines = 1).size.width <= constraints.maxWidth - chrome
        val shown = SearchCopy.shown(mode, enabled, fits)
        ChromeSurface(
            onClick = if (enabled) onClick else null,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics {
                contentDescription = text
                role = Role.Button
                if (!enabled) disabled()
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
 * form never spans a wide screen. In portrait the Material default applies.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun sheetMaxWidth(): Dp =
    if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE) LANDSCAPE_SHEET_MAX else BottomSheetDefaults.SheetMaxWidth

private val LANDSCAPE_SHEET_MAX = 480.dp
