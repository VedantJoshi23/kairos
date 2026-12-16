package io.github.vedantjoshi23.kairos.feature.map.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.DraggableState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.vedantjoshi23.kairos.core.designsystem.ChromeSurface
import io.github.vedantjoshi23.kairos.core.designsystem.KairosIcons
import io.github.vedantjoshi23.kairos.core.designsystem.TourKeys
import io.github.vedantjoshi23.kairos.core.designsystem.motionMs
import io.github.vedantjoshi23.kairos.core.designsystem.tourTarget
import kotlin.math.abs
import kotlin.math.roundToInt

/** The search bar never grows past this, so in landscape it stays a bar, not a banner. */
private val SEARCH_BAR_MAX = 560.dp

/**
 * The top bar (layout rework; UX-BRIEF §3.2 amended): the search bar pinned at the top, then the
 * map style pill and Settings, each 48 dp tall; the pill drops to a second row when they don't
 * fit ([TopRowFit]). The compass appears below, right-aligned, only when the map is rotated.
 * [onBarBottom] reports the bar's bottom edge in root pixels.
 */
@Composable
internal fun MapTopChrome(
    searchBar: (@Composable (Modifier) -> Unit)?,
    banner: (@Composable () -> Unit)?,
    statusPill: (@Composable () -> Unit)?,
    skins: MapSkins,
    onOpenPicker: () -> Unit,
    onOpenSettings: () -> Unit,
    bearing: Float,
    onNorth: () -> Unit,
    onBarBottom: (Float) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth().statusBarsPadding().displayCutoutPadding().padding(start = 16.dp, end = 16.dp, top = 8.dp)) {
        val stacked = TopRowFit.stacked(maxWidth.value, LocalDensity.current.fontScale)
        val pillMax = TopRowFit.pillMaxDp(maxWidth.value, stacked).dp
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(
                Modifier.fillMaxWidth().onGloballyPositioned { onBarBottom(it.positionInRoot().y + it.size.height) },
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        searchBar?.invoke(Modifier.widthIn(max = SEARCH_BAR_MAX).fillMaxWidth())
                    }
                    if (!stacked) {
                        Spacer(Modifier.width(8.dp))
                        MapStylePill(skins, onOpenPicker, Modifier.widthIn(min = TopRowFit.PILL_MIN_DP.dp, max = pillMax))
                    }
                    Spacer(Modifier.width(8.dp))
                    RoundButton(KairosIcons.Settings, "Settings", onOpenSettings, Modifier.tourTarget(TourKeys.SETTINGS))
                }
                if (stacked) MapStylePill(skins, onOpenPicker, Modifier.widthIn(min = TopRowFit.PILL_MIN_DP.dp, max = pillMax))
                statusPill?.let { pill -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { pill() } }
                banner?.invoke()
            }
            AnimatedVisibility(
                visible = abs(bearing) > 0.5f,
                enter = fadeIn(tween(motionMs(150))),
                exit = fadeOut(tween(motionMs(150))),
                modifier = Modifier.align(Alignment.End),
            ) {
                ChromeSurface(onClick = onNorth, modifier = Modifier.size(48.dp).semantics { contentDescription = "Reset map to north" }) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(KairosIcons.Navigation, null, modifier = Modifier.size(22.dp).rotate(-bearing), tint = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}

/**
 * The map style pill (UX-BRIEF §3.2; back by owner request, 2026-12-14): 48 dp tall and wider
 * than tall, the layers icon, the style's name (ellipsised), a 3D badge when 3D is drawn, and
 * the expand mark. A tap opens the skin picker; a horizontal swipe (more than 48 dp, or a fling
 * above 600 dp/s) steps through the skins in catalogue order, which is the swipe strip
 * FEAT-SKINNED-MAP §3 requires, and the content follows the finger a little so the swipe is
 * felt. TalkBack reads the current style and offers "Next map style" and "Previous map style".
 */
@Composable
fun MapStylePill(skins: MapSkins, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val ordered = SkinNames.sorted(skins.skins)
    val index = ordered.indexOfFirst { it.id == skins.selectedSkin }
    fun step(by: Int) {
        if (ordered.isEmpty()) return
        skins.onSelectSkin(ordered[((if (index < 0) 0 else index) + by).mod(ordered.size)].id)
    }
    val drag = remember { mutableFloatStateOf(0f) }
    val swipe = rememberDraggableState { drag.floatValue += it }
    val density = LocalDensity.current
    val threshold = with(density) { 48.dp.toPx() }
    val fling = with(density) { 600.dp.toPx() }
    val name = skins.selected?.let { SkinNames.of(it.id) } ?: "Map style"
    val threeD = if (skins.tilted) ", 3D" else ""
    ChromeSurface(
        onClick = onOpen,
        modifier = modifier.height(48.dp)
            .tourTarget(TourKeys.STYLE)
            .styleSwipe(swipe, drag, threshold, fling, ::step)
            .semantics {
                contentDescription = "Map style: $name$threeD. Double-tap to open map styles."
                customActions = listOf(
                    CustomAccessibilityAction("Next map style") {
                        step(1)
                        true
                    },
                    CustomAccessibilityAction("Previous map style") {
                        step(-1)
                        true
                    },
                )
            },
    ) {
        PillContent(name, skins.tilted, drag)
    }
}

/**
 * The swipe strip: a drag of more than 48 dp, or a fling above 600 dp/s, steps one style; to the
 * left is the next. [drag] holds the distance so far, for the content to follow the finger;
 * [threshold] and [fling] are in pixels.
 */
private fun Modifier.styleSwipe(state: DraggableState, drag: MutableFloatState, threshold: Float, fling: Float, step: (Int) -> Unit): Modifier =
    draggable(
        state,
        Orientation.Horizontal,
        onDragStarted = { drag.floatValue = 0f },
        onDragStopped = { velocity ->
            val moved = drag.floatValue
            if (moved < -threshold || velocity < -fling) {
                step(1)
            } else if (moved > threshold || velocity > fling) {
                step(-1)
            }
            drag.floatValue = 0f
        },
    )

@Composable
private fun PillContent(name: String, tilted: Boolean, drag: MutableFloatState) {
    val nudge = with(LocalDensity.current) { 16.dp.toPx() }
    Row(
        Modifier.padding(start = 14.dp, end = 10.dp)
            .offset { IntOffset((drag.floatValue * 0.25f).coerceIn(-nudge, nudge).roundToInt(), 0) }
            .clearAndSetSemantics { },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(KairosIcons.Layers, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(8.dp))
        Crossfade(name, animationSpec = tween(motionMs(150)), label = "skin-name", modifier = Modifier.weight(1f, fill = false)) {
            Text(it, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (tilted) {
            Spacer(Modifier.width(4.dp))
            ThreeDBadge()
        }
        Icon(KairosIcons.ExpandMore, null, Modifier.size(18.dp))
    }
}

@Composable
internal fun RoundButton(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ChromeSurface(onClick = onClick, modifier = modifier.size(48.dp).semantics { contentDescription = description }) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurface) }
    }
}
