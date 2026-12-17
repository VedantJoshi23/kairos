package io.github.vedantjoshi23.kairos.feature.map.ui

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.vedantjoshi23.kairos.core.designsystem.ChromeSurface
import io.github.vedantjoshi23.kairos.core.designsystem.KairosIcons
import io.github.vedantjoshi23.kairos.core.designsystem.TourKeys
import io.github.vedantjoshi23.kairos.core.designsystem.motionMs
import io.github.vedantjoshi23.kairos.core.designsystem.tourTarget
import io.github.vedantjoshi23.kairos.feature.map.domain.SkinMeta
import io.github.vedantjoshi23.kairos.feature.map.platform.CameraRequest

private val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
private val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)

/** In portrait the slot and every bottom sheet are at most this wide, centred, so a card never spans a tablet (bug-bash item 11). */
const val SHEET_MAX_WIDTH_DP = 560
private val SHEET_MAX_WIDTH = SHEET_MAX_WIDTH_DP.dp

/** In landscape the slot is at most this wide, anchored to the start edge beside the rail. */
private val LANDSCAPE_SLOT_MAX = 480.dp

/**
 * The bottom chrome. Portrait: the credits and the right rail in one row, then the chips above
 * the slot, then the slot, full width. Landscape: the slot column is width-capped and anchored
 * to the start edge, and the rail stands at the end edge beside it, so a card never spans the
 * screen. Either way the slot scrolls within [ChromeMetrics.slotMaxHeight].
 */
@Composable
internal fun MapBottomChrome(
    metrics: ChromeMetrics,
    sheetCoverPx: Int,
    rail: RailContent,
    onShowCredits: () -> Unit,
    aboveSlot: @Composable () -> Unit,
    slotKey: Any?,
    slot: @Composable (Any?) -> Unit,
) {
    val config = LocalConfiguration.current
    val landscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE
    val density = LocalDensity.current
    // A bottom sheet is a window above this one. While map shows above it, the credit rides on top of the sheet and the
    // rest of the chrome (card, rail, chips) is hidden whenever a sheet is open; a sheet that leaves no room (full height) lifts nothing.
    val lifted = metrics.creditLifted(sheetCoverPx, density)
    // Bug 18: while any sheet is open the card, rail and chips stay hidden, expanded or not (a tablet's capped sheet
    // would otherwise leave them showing beside it).
    val sheetOpen = chromeHiddenBehindSheet(sheetCoverPx)
    val bottomPad = if (lifted) with(density) { sheetCoverPx.toDp() } + 8.dp else 12.dp
    val inset = if (lifted) Modifier else Modifier.navigationBarsPadding()
    Box(Modifier.fillMaxSize().then(inset).displayCutoutPadding().padding(start = 16.dp, end = 16.dp, bottom = bottomPad)) {
        val columnWidth = when {
            landscape -> Modifier.width(landscapeSlotWidth(config.screenWidthDp))
            else -> Modifier.widthIn(max = SHEET_MAX_WIDTH).fillMaxWidth()
        }
        Column(
            Modifier.align(if (landscape) Alignment.BottomStart else Alignment.BottomCenter).then(columnWidth).onGloballyPositioned {
                metrics.bottomTopPx = it.positionInRoot().y
                metrics.bottomEdgePx = it.positionInRoot().y + it.size.height
            },
        ) {
            Column(Modifier.fillMaxWidth().onGloballyPositioned { metrics.aboveSlotPx = it.size.height.toFloat() }) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    CreditsPill(onShowCredits) { metrics.creditBottomPx = it }
                    if (!landscape && !sheetOpen) {
                        Spacer(Modifier.weight(1f))
                        RightRail(rail)
                    }
                }
                if (!sheetOpen) {
                    Spacer(Modifier.height(if (landscape) 12.dp else 16.dp))
                    aboveSlot()
                }
            }
            if (!sheetOpen) SlotHost(slotKey, metrics.slotMaxHeight(density), slot)
        }
        if (landscape && !sheetOpen) RightRail(rail, Modifier.align(Alignment.BottomEnd))
    }
}

/** The landscape slot width: at most 480 dp, and always leaving room for the rail (56 dp + gaps). */
private fun landscapeSlotWidth(screenWidthDp: Int): Dp = (screenWidthDp - 120).coerceIn(280, LANDSCAPE_SLOT_MAX.value.toInt()).dp

@Composable
private fun SlotHost(slotKey: Any?, maxHeight: Dp, slot: @Composable (Any?) -> Unit) {
    val enterMs = motionMs(250)
    val exitMs = motionMs(200)
    AnimatedContent(
        // A tall occupant scrolls inside the slot, so the slot never reaches the top bar and never
        // clips its actions (QA F5; the layout rework's landscape check).
        modifier = Modifier.fillMaxWidth().heightIn(max = maxHeight).verticalScroll(rememberScrollState()),
        targetState = slotKey,
        transitionSpec = {
            (slideInVertically(tween(enterMs, easing = EmphasizedDecelerate)) { it / 4 } + fadeIn(tween(enterMs)))
                .togetherWith(slideOutVertically(tween(exitMs, easing = EmphasizedAccelerate)) { it / 4 } + fadeOut(tween(exitMs)))
        },
        label = "bottom-slot",
    ) { key -> slot(key) }
}

/** "© OpenStreetMap", with room before it for MapLibre's attribution "i" (EVD-057). */
@Composable
private fun CreditsPill(onShowCredits: () -> Unit, onBottom: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        // The MapLibre attribution "i" is drawn by the map in this 28 dp slot, centred on the pill:
        // an opaque pill over it would hide it.
        Spacer(Modifier.width(28.dp))
        ChromeSurface(
            onClick = onShowCredits,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.height(28.dp).onGloballyPositioned { onBottom(it.positionInRoot().y + it.size.height) }
                .semantics { contentDescription = "Map credits: OpenStreetMap contributors" },
        ) {
            Box(Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                Text("© OpenStreetMap", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun RightRail(rail: RailContent, modifier: Modifier = Modifier) {
    AnimatedVisibility(visible = rail.visible, modifier = modifier, enter = fadeIn(tween(motionMs(150))), exit = fadeOut(tween(motionMs(150)))) {
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            rail.modeButton?.invoke()
            val selected = rail.skins.selected
            if (selected?.is3D == true) FlatToggle(rail.skins, rail.onCameraRequest)
            LocateFab(rail.locate, rail.onLocateMe)
        }
    }
}

@Composable
private fun FlatToggle(skins: MapSkins, onCameraRequest: (CameraRequest) -> Unit) {
    val flat = skins.flat
    ChromeSurface(
        onClick = {
            skins.onFlatChange(!flat)
            if (flat) onCameraRequest(CameraRequest.ZoomAtLeast(ZOOM_3D))
        },
        modifier = Modifier.size(48.dp).semantics { contentDescription = if (flat) "Switch to 3D view" else "Switch to flat 2D view" },
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(if (flat) KairosIcons.Map else KairosIcons.ViewInAr, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurface)
            Text(if (flat) "2D" else "3D", fontSize = 10.sp, lineHeight = 12.sp, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** 3D buildings start at z13 (skin styles); the 3D button opens a little closer so they read as a city (KC-181). */
private const val ZOOM_3D = 15.5

/** The locate-me button; during a trip it is the "Re-centre" control (FEAT-TURN-BY-TURN §3 Map). */
@Composable
fun LocateFab(state: LocateState, onClick: () -> Unit) {
    val description = when (state) {
        LocateState.FOLLOWING -> "Stop following my location"
        LocateState.DENIED -> "Location is off. Show my location"
        LocateState.RECENTRE -> "Re-centre on my location"
        else -> "Show my location"
    }
    FloatingActionButton(
        onClick = onClick,
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.size(56.dp).tourTarget(TourKeys.LOCATE).semantics { contentDescription = description },
    ) {
        Box(contentAlignment = Alignment.Center) {
            when (state) {
                LocateState.SEARCHING -> {
                    CircularProgressIndicator(Modifier.size(40.dp), strokeWidth = 2.dp)
                    Icon(KairosIcons.LocationSearching, null)
                }
                LocateState.FOLLOWING -> Icon(KairosIcons.MyLocationFilled, null)
                LocateState.DENIED -> Icon(KairosIcons.LocationDisabled, null)
                LocateState.IDLE, LocateState.RECENTRE -> Icon(KairosIcons.MyLocation, null)
            }
        }
    }
}

/** The skin picker in the bottom slot: non-modal, so the map stays visible while comparing (§3.3). */
@Composable
internal fun SkinPickerCard(skins: List<SkinMeta>, selectedId: String, onSelect: (String) -> Unit, onClose: () -> Unit) {
    ChromeSurface(shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 20.dp)) {
            Box(Modifier.fillMaxWidth().padding(end = 12.dp), contentAlignment = Alignment.Center) {
                HorizontalDivider(Modifier.width(32.dp), thickness = 4.dp, color = MaterialTheme.colorScheme.outlineVariant)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Map style", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                // The picker stays open after a pick so skins can be compared (§3.3); "Done" says how to leave.
                TextButton(onClick = onClose, modifier = Modifier.heightIn(min = 48.dp)) { Text("Done") }
                IconButton(onClick = onClose, modifier = Modifier.semantics { contentDescription = "Close map styles" }) {
                    Icon(KairosIcons.Close, null)
                }
            }
            SkinPickerGrid(skins, selectedId, onSelect, Modifier.padding(end = 12.dp, top = 8.dp))
        }
    }
}

/** Bug 18: the pin or trip card, the rail and the chips are hidden whenever a sheet covers any of the screen. */
fun chromeHiddenBehindSheet(sheetCoverPx: Int): Boolean = sheetCoverPx > 0
