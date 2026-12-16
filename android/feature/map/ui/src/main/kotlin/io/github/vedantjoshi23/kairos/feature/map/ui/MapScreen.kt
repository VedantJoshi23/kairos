package io.github.vedantjoshi23.kairos.feature.map.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.vedantjoshi23.kairos.core.designsystem.LocalReducedMotion
import io.github.vedantjoshi23.kairos.feature.map.domain.SkinMeta
import io.github.vedantjoshi23.kairos.feature.map.platform.CameraRequest
import io.github.vedantjoshi23.kairos.feature.map.platform.KairosMap
import io.github.vedantjoshi23.kairos.feature.map.platform.Overlay

/**
 * How much of the screen's bottom a bottom sheet covers, in pixels of the sheet's window (0 with none open). The sheet is
 * its own window above the map, so it reports itself here; the map lifts its credit above it, so the attribution stays
 * visible while any of the map is (Law 11 and the ODbL: STD-COMPLIANCE).
 */
@Stable
class SheetCover {
    var px by mutableIntStateOf(0)

    /** Set by the map: its credit row rides above the sheet (44 dp or more of map shows above it). */
    var creditLifted by mutableStateOf(false)

    /** Opens the map credits dialog, for a sheet that leaves too little map for the credit (DIV-029 L1). */
    var onShowCredits: () -> Unit = {}

    /** True while a sheet is open and the map's credit is not lifted above it: the sheet carries the credit itself. */
    val needsOwnCredit: Boolean get() = px > 0 && !creditLifted
}

/** The locate-me button's state (UX-BRIEF §3.2). RECENTRE: during a trip, after a pan, it brings the camera back and resumes following. */
enum class LocateState { IDLE, SEARCHING, FOLLOWING, DENIED, RECENTRE }

/** The skin controls on the home map: the catalogue, the chosen skin and 2D/3D. */
class MapSkins(
    val skins: List<SkinMeta>,
    val selectedSkin: String,
    val onSelectSkin: (String) -> Unit,
    val flat: Boolean,
    val onFlatChange: (Boolean) -> Unit,
    val showGrid: Boolean,
) {
    val selected: SkinMeta? get() = skins.firstOrNull { it.id == selectedSkin }

    /** 3D buildings are drawn: a 3D skin with 3D on. */
    val tilted: Boolean get() = selected?.is3D == true && !flat
}

/**
 * Home map (UX-BRIEF §3.2, amended by the layout rework, DIV-015): full-bleed map; a top bar
 * with the persistent search bar ([searchBar], supplied by app/), the map style button and
 * Settings; a right rail in the thumb zone with the travel mode ([modeButton],
 * FEAT-COMMUTE-MODE), 2D/3D and locate-me; and one bottom-slot occupant chosen by app/. In
 * landscape the slot is width-capped and anchored to the start edge, beside the rail, and
 * scrolls within the height between the top bar and the bottom, so it never clips an action.
 * The skin picker takes the slot while it is open. [onCameraIdle] reports the viewport centre
 * once the camera settles: the search bias.
 */
@Composable
fun MapScreen(
    onMapError: (Throwable) -> Unit,
    styleJson: String,
    overlays: List<Overlay>,
    camera: CameraRequest?,
    onCameraRequest: (CameraRequest) -> Unit,
    onLongPress: (Double, Double) -> Unit,
    onUserPan: () -> Unit,
    locate: LocateState,
    onLocateMe: () -> Unit,
    skins: MapSkins,
    onOpenSettings: () -> Unit,
    onShowCredits: () -> Unit,
    slotKey: Any?,
    bottomSlot: @Composable () -> Unit,
    aboveSlot: @Composable () -> Unit = {},
    modeButton: (@Composable () -> Unit)? = null,
    searchBar: (@Composable (Modifier) -> Unit)? = null,
    /** Turn-by-turn guidance's maneuver banner (FEAT-TURN-BY-TURN §3), under the top bar; the slot's room is measured below it. */
    banner: (@Composable () -> Unit)? = null,
    /** A status pill under the top row, centred (UX-18's offline indicator); null shows nothing. */
    statusPill: (@Composable () -> Unit)? = null,
    onCameraIdle: (lat: Double, lon: Double) -> Unit = { _, _ -> },
    /** The open bottom sheet's cover; the credit rides above it (Law 11 attribution). */
    sheetCover: SheetCover = remember { SheetCover() },
) {
    val density = LocalDensity.current
    val screenPx = with(density) { LocalConfiguration.current.screenHeightDp.dp.toPx() }
    val metrics = remember { ChromeMetrics(screenPx) }
    var pickerOpen by remember { mutableStateOf(false) }
    var bearing by remember { mutableFloatStateOf(0f) }
    // A new occupant (a dropped pin, a started trip) takes the slot back from the picker.
    LaunchedEffect(slotKey) { pickerOpen = false }
    BackHandler(enabled = pickerOpen) { pickerOpen = false }

    Box(Modifier.fillMaxSize().onGloballyPositioned { metrics.rootHeightPx = it.size.height.toFloat() }) {
        MapLayer(
            styleJson = styleJson,
            overlays = overlays,
            camera = camera,
            skins = skins,
            metrics = metrics,
            onLongPress = onLongPress,
            onUserPan = onUserPan,
            onError = onMapError,
            onCameraIdle = onCameraIdle,
            onBearingChange = { bearing = it },
        )
        val creditLifted = metrics.creditLifted(sheetCover.px, LocalDensity.current)
        SideEffect { sheetCover.creditLifted = creditLifted }
        StatusBarScrim(light = skins.selected?.isLight != false)
        MapTopChrome(
            searchBar = searchBar,
            banner = banner,
            statusPill = statusPill,
            skins = skins,
            onOpenPicker = { pickerOpen = !pickerOpen },
            onOpenSettings = onOpenSettings,
            bearing = bearing,
            onNorth = { onCameraRequest(CameraRequest.North()) },
            onBarBottom = { metrics.topBarBottomPx = it },
        )
        MapBottomChrome(
            metrics = metrics,
            sheetCoverPx = sheetCover.px,
            rail = RailContent(skins, modeButton, locate, onLocateMe, onCameraRequest, visible = !pickerOpen),
            onShowCredits = onShowCredits,
            aboveSlot = aboveSlot,
            slotKey = if (pickerOpen) PickerKey else slotKey,
            slot = { key ->
                if (key == PickerKey) {
                    SkinPickerCard(skins.skins, skins.selectedSkin, skins.onSelectSkin, onClose = { pickerOpen = false })
                } else {
                    bottomSlot()
                }
            },
        )
    }
}

internal object PickerKey

/** What the right rail shows, top to bottom: the travel mode, 2D/3D (3D skins only) and locate-me. */
internal class RailContent(
    val skins: MapSkins,
    val modeButton: (@Composable () -> Unit)?,
    val locate: LocateState,
    val onLocateMe: () -> Unit,
    val onCameraRequest: (CameraRequest) -> Unit,
    /** Hidden while the picker is open, so locate-me never leaves the thumb zone (P1-6). */
    val visible: Boolean,
)

@Composable
private fun MapLayer(
    styleJson: String,
    overlays: List<Overlay>,
    camera: CameraRequest?,
    skins: MapSkins,
    metrics: ChromeMetrics,
    onLongPress: (Double, Double) -> Unit,
    onUserPan: () -> Unit,
    onError: (Throwable) -> Unit,
    onCameraIdle: (lat: Double, lon: Double) -> Unit,
    onBearingChange: (Float) -> Unit,
) {
    val density = LocalDensity.current
    KairosMap(
        styleJson = styleJson,
        overlays = overlays,
        showGrid = skins.showGrid,
        tilted = skins.tilted,
        camera = camera,
        animate = !LocalReducedMotion.current,
        // Below the top bar and whatever hangs from it (the guidance banner), so "You" and the route are not under it.
        topPaddingDp = metrics.mapTopPaddingDp(density),
        bottomPaddingPx = metrics.mapBottomPaddingPx(),
        attributionBottomPx = metrics.attributionBottomPx(density),
        // The "i" sits on the map itself, so it follows the skin's brightness, not the app theme.
        attributionTint = if (skins.selected?.isLight != false) 0xFF0E1A24.toInt() else 0xFFFFFFFF.toInt(),
        onLongPress = onLongPress,
        onBearingChange = onBearingChange,
        onUserPan = onUserPan,
        onError = onError,
        modifier = Modifier.fillMaxSize(),
        onCameraIdle = onCameraIdle,
    )
}

/**
 * Where the chrome sits, measured in root pixels: the map pads its camera and its attribution
 * from these, and the bottom slot takes the height left between the top bar and the bottom.
 */
@Stable
internal class ChromeMetrics(initialHeightPx: Float) {
    var rootHeightPx by mutableFloatStateOf(initialHeightPx)

    /** The bottom edge of the top bar (search, map style, Settings). */
    var topBarBottomPx by mutableFloatStateOf(0f)

    /** The top edge of the bottom chrome (the column holding the slot). */
    var bottomTopPx by mutableFloatStateOf(initialHeightPx)

    /** The bottom edge of the bottom chrome: fixed by the navigation bar and the margin. */
    var bottomEdgePx by mutableFloatStateOf(initialHeightPx)

    /** The height of what sits above the slot in its column (credits, rail in portrait, chips). */
    var aboveSlotPx by mutableFloatStateOf(0f)

    /** The bottom of the "© OpenStreetMap" pill, so MapLibre's "i" centres on it. */
    var creditBottomPx by mutableFloatStateOf(initialHeightPx)

    /** The camera's top padding in dp: the top bar's bottom edge and a small gap, never under 72 (the bar alone). */
    fun mapTopPaddingDp(density: Density): Int = with(density) { (topBarBottomPx.toDp().value + 8f).toInt().coerceAtLeast(72) }

    /** True when a sheet covering [sheetCoverPx] leaves the credit room (44 dp) between the top bar and its top edge. */
    fun creditLifted(sheetCoverPx: Int, density: Density): Boolean =
        sheetCoverPx > 0 && rootHeightPx - sheetCoverPx - topBarBottomPx >= with(density) { 44.dp.toPx() }

    fun mapBottomPaddingPx(): Int = (rootHeightPx - bottomTopPx).toInt().coerceAtLeast(0)

    // Centres the "i" on the 28 dp pill. 13 dp, measured on device: the 21 dp icon plus
    // MapLibre's own padding below it (EVD-057).
    fun attributionBottomPx(density: Density): Int = (rootHeightPx - creditBottomPx + with(density) { 13.dp.toPx() }).toInt().coerceAtLeast(0)

    /**
     * The slot's most height: from the top bar (plus a 16 dp gap) down to the bottom edge, less
     * what sits above the slot in its column. Never under 120 dp, so a tiny window still scrolls.
     */
    fun slotMaxHeight(density: Density): Dp = with(density) {
        val room = bottomEdgePx - topBarBottomPx - aboveSlotPx - 16.dp.toPx()
        room.toDp().coerceAtLeast(120.dp)
    }
}

/**
 * A scrim behind the status bar, so its icons read over map labels: the colour of the skin's land, opaque at the top and
 * clear below. The icons themselves follow the skin (UX-BRIEF §1.3 rule 4), so the scrim and the icons always contrast.
 */
@Composable
private fun StatusBarScrim(light: Boolean) {
    val bar = with(LocalDensity.current) { WindowInsets.statusBars.getTop(this).toDp() }
    val base = if (light) Color.White else Color.Black
    Box(
        Modifier.fillMaxWidth().height(bar + 16.dp)
            .background(Brush.verticalGradient(listOf(base.copy(alpha = if (light) 0.72f else 0.55f), base.copy(alpha = 0f)))),
    )
}
