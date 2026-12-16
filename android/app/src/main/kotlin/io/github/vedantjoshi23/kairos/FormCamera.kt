package io.github.vedantjoshi23.kairos

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.vedantjoshi23.kairos.feature.map.platform.CameraRequest
import io.github.vedantjoshi23.kairos.feature.map.ui.SheetCover
import io.github.vedantjoshi23.kairos.feature.trip.ui.PreviewRing
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/*
 * UX-19 (KC-285): while the arm form, the edit form or a stop editor is open, the camera frames the largest alarm
 * circle, and the form sits low enough to leave it visible. A half-height form with a button to expand it; the camera
 * moves once per change of the largest circle, never follows the user (KC-233). Circles are straight-line
 * radii (Law 2); nothing here is logged (Law 8).
 */

/** The sizes shared by the compact form and the camera that frames around it. */
object FormSheetSizing {
    /** The compact form takes this share of the room the sheet may use. */
    const val COMPACT_FRACTION = 0.5f

    /** But never less than this: the header, a row or two and the save bar must fit (200% font, landscape). */
    const val COMPACT_MIN_DP = 240f

    /** The height of the compact form for a sheet that may be [availableDp] tall. */
    fun compactDp(availableDp: Float): Float = min(availableDp, max(availableDp * COMPACT_FRACTION, COMPACT_MIN_DP))

    /** True when compacting leaves less than 15% of the room to the map: the form then stays full (tiny landscape). */
    fun worthCompacting(availableDp: Float): Boolean = compactDp(availableDp) <= availableDp * MAX_SHARE
    private const val MAX_SHARE = 0.85f
}

/** One circle's outline points and the key that tells when the framing must be redone. */
object CircleFraming {
    private const val M_PER_DEG = 111_195.0
    private const val MAX_LAT = 85.0

    /** A ring's largest circle: the part of [PreviewRing] that decides the framing. */
    data class Largest(val lat: Double, val lon: Double, val radiusM: Double) {
        override fun toString(): String = "Largest(radius)" // positions are never logged (Law 8)
    }

    fun largest(rings: List<PreviewRing>): List<Largest> =
        rings.mapNotNull { r -> r.radiiM.maxOrNull()?.let { Largest(r.lat, r.lon, it) } }

    /** Four points on the largest circle of each ring, north, south, east and west: what the camera must fit. */
    fun points(rings: List<PreviewRing>): List<Pair<Double, Double>> = largest(rings).flatMap { c ->
        val dLat = c.radiusM / M_PER_DEG
        val cosLat = max(cos(Math.toRadians(c.lat.coerceIn(-MAX_LAT, MAX_LAT))), 0.01)
        val dLon = c.radiusM / (M_PER_DEG * cosLat)
        val lat = c.lat.coerceIn(-MAX_LAT, MAX_LAT)
        listOf(
            (lat + dLat).coerceIn(-MAX_LAT, MAX_LAT) to c.lon,
            (lat - dLat).coerceIn(-MAX_LAT, MAX_LAT) to c.lon,
            lat to (c.lon + dLon).coerceIn(-180.0, 180.0),
            lat to (c.lon - dLon).coerceIn(-180.0, 180.0),
        )
    }

    /** True when going from [old] to [new] needs the camera framed again: a new circle or a changed radius, not a nudge. */
    fun changed(old: List<Largest>, new: List<Largest>): Boolean =
        old.size != new.size || old.zip(new).any { (a, b) -> a.radiusM != b.radiusM || abs(a.lat - b.lat) > EPS || abs(a.lon - b.lon) > EPS }

    private const val EPS = 1e-6
}

/**
 * Frames the largest circle of [rings] whenever they open or change, with [reserveBottomDp] of the map's bottom
 * kept clear for the form. Does nothing when no form reports circles, and never moves the camera back when one closes.
 */
@Composable
internal fun FitToFormCircles(rings: List<PreviewRing>, reserveBottomDp: Float, onCamera: (CameraRequest) -> Unit) {
    val largest = CircleFraming.largest(rings)
    val density = LocalDensity.current.density
    var last by remember { mutableStateOf<List<CircleFraming.Largest>>(emptyList()) }
    LaunchedEffect(largest) {
        if (largest.isNotEmpty() && CircleFraming.changed(last, largest)) {
            onCamera(CameraRequest.Fit(CircleFraming.points(rings), reserveBottomPx = (reserveBottomDp * density).toInt()))
        }
        last = largest
    }
}

/**
 * Whether the compact form is expanded, and whether it can be at all. It lives with the sheet's handle row, which
 * carries the expand button, so the button takes no row of its own above the form.
 */
@Stable
internal class FormSheetExpansion {
    var expanded by mutableStateOf(false)
    var compactable by mutableStateOf(false)
}

@Composable
internal fun rememberFormSheetExpansion(): FormSheetExpansion = rememberSaveable(
    saver = Saver(save = { it.expanded }, restore = { FormSheetExpansion().also { e -> e.expanded = it } }),
) { FormSheetExpansion() }

/**
 * A sheet's drag handle row (bug-bash item 12): the handle, centred, and for a form that can be compact the "Expand form"
 * / "Show map" button at the end, on the same 48 dp row. It also tells the map where the sheet's top edge is
 * ([cover]), so the map's credit can ride above the sheet (Law 11 attribution).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SheetHandle(cover: SheetCover?, expansion: FormSheetExpansion? = null) {
    val view = LocalView.current
    DisposableEffect(cover) { onDispose { cover?.px = 0 } }
    Box(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).onGloballyPositioned {
            cover?.px = (view.rootView.height - it.positionInWindow().y).roundToInt().coerceAtLeast(0)
        },
    ) {
        BottomSheetDefaults.DragHandle(Modifier.align(Alignment.Center))
        // DIV-029 L1: with under 44 dp of map above the sheet the map's credit has no room, so the sheet carries it.
        if (cover?.needsOwnCredit == true) {
            TextButton(
                onClick = cover.onShowCredits,
                modifier = Modifier.align(Alignment.CenterStart).heightIn(min = 48.dp)
                    .clearAndSetSemantics {
                        contentDescription = "Map credits"
                        role = Role.Button
                        onClick {
                            cover.onShowCredits()
                            true
                        }
                    },
            ) { Text("© OpenStreetMap", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        if (expansion?.compactable == true) {
            TextButton(
                onClick = { expansion.expanded = !expansion.expanded },
                modifier = Modifier.align(Alignment.CenterEnd).heightIn(min = 48.dp)
                    .semantics { stateDescription = if (expansion.expanded) "Form expanded" else "Map in view" },
            ) { Text(if (expansion.expanded) "Show map" else "Expand form") }
        }
    }
}

/**
 * A form sheet's body at half height, so the map and its circle stay visible above it; the button that expands it to
 * full height and back is in the handle row ([SheetHandle]). The form inside keeps its own scrolling and save bar, so
 * Save is reachable in both (Law 14); at 200% font it scrolls. Where half would leave too little room (a short
 * landscape screen) it stays full.
 */
@Composable
internal fun FormSheetBody(expansion: FormSheetExpansion, content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val compact = FormSheetSizing.worthCompacting(maxHeight.value)
        SideEffect { expansion.compactable = compact }
        val height: Dp = if (compact && !expansion.expanded) FormSheetSizing.compactDp(maxHeight.value).dp else maxHeight
        Box(Modifier.fillMaxWidth().height(height)) { content() }
    }
}

/**
 * How much of the map's bottom the compact form covers, in dp: what the camera keeps clear. Zero where the form stays
 * full height. The sheet may use the screen less the status bar and the 24 dp gap above it (insets respected).
 */
@Composable
internal fun formSheetReserveDp(): Float {
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding().value
    val available = LocalConfiguration.current.screenHeightDp - statusBar - SHEET_TOP_GAP_DP
    return if (FormSheetSizing.worthCompacting(available)) FormSheetSizing.compactDp(available) else 0f
}

private const val SHEET_TOP_GAP_DP = 24f

/** A picked search result is brought to at least this zoom, once (KC-286). */
internal const val PICKED_PLACE_ZOOM = 14.0

/** The sheets that hold a form with alarm circles (UX-19); the lists do not. */
internal fun ErrandSheet.showsCircles(): Boolean =
    this is ErrandSheet.EditPlanStop || this is ErrandSheet.EditTripStop || this is ErrandSheet.AddTripStop || this is ErrandSheet.EditAlarms
