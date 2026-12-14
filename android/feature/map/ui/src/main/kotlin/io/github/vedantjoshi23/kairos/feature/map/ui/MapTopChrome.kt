package io.github.vedantjoshi23.kairos.feature.map.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.vedantjoshi23.kairos.core.designsystem.ChromeSurface
import io.github.vedantjoshi23.kairos.core.designsystem.KairosIcons
import io.github.vedantjoshi23.kairos.core.designsystem.motionMs
import kotlin.math.abs

/** The search bar never grows past this, so in landscape it stays a bar, not a banner. */
private val SEARCH_BAR_MAX = 560.dp

/**
 * The top bar (layout rework; UX-BRIEF §3.2 amended): the search bar pinned at the top and
 * filling the row, then the map style button and Settings, each 48 dp. The compass appears
 * below it, right-aligned, only when the map is rotated. [onBarBottom] reports the bar's bottom
 * edge in root pixels.
 */
@Composable
internal fun MapTopChrome(
    searchBar: (@Composable (Modifier) -> Unit)?,
    skins: MapSkins,
    onOpenPicker: () -> Unit,
    onOpenSettings: () -> Unit,
    bearing: Float,
    onNorth: () -> Unit,
    onBarBottom: (Float) -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().statusBarsPadding().displayCutoutPadding().padding(start = 16.dp, end = 16.dp, top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().onGloballyPositioned { onBarBottom(it.positionInRoot().y + it.size.height) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) {
                searchBar?.invoke(Modifier.widthIn(max = SEARCH_BAR_MAX).fillMaxWidth())
            }
            Spacer(Modifier.width(8.dp))
            MapStyleButton(skins, onOpenPicker)
            Spacer(Modifier.width(8.dp))
            RoundButton(KairosIcons.Settings, "Settings", onOpenSettings)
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

/**
 * The map style button: 48 dp, the layers icon. A tap opens the skin picker; a horizontal swipe
 * (more than 48 dp, or a fling above 600 dp/s) steps through the skins in catalogue order, which
 * is the swipe strip FEAT-SKINNED-MAP §3 requires. TalkBack reads the current style and offers
 * "Next map style" and "Previous map style".
 */
@Composable
private fun MapStyleButton(skins: MapSkins, onOpen: () -> Unit) {
    val ordered = SkinNames.sorted(skins.skins)
    val index = ordered.indexOfFirst { it.id == skins.selectedSkin }
    fun step(by: Int) {
        if (ordered.isEmpty()) return
        skins.onSelectSkin(ordered[((if (index < 0) 0 else index) + by).mod(ordered.size)].id)
    }
    var drag by remember { mutableFloatStateOf(0f) }
    val threshold = with(LocalDensity.current) { 48.dp.toPx() }
    val name = skins.selected?.let { SkinNames.of(it.id) } ?: "Map style"
    val threeD = if (skins.tilted) ", 3D" else ""
    ChromeSurface(
        onClick = onOpen,
        modifier = Modifier.size(48.dp)
            .draggable(
                rememberDraggableState { drag += it },
                Orientation.Horizontal,
                onDragStarted = { drag = 0f },
                onDragStopped = { velocity ->
                    if (drag < -threshold || velocity < -600f) {
                        step(1)
                    } else if (drag > threshold || velocity > 600f) {
                        step(-1)
                    }
                    drag = 0f
                },
            )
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
        Box(contentAlignment = Alignment.Center) { Icon(KairosIcons.Layers, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary) }
    }
}

@Composable
internal fun RoundButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    ChromeSurface(onClick = onClick, modifier = Modifier.size(48.dp).semantics { contentDescription = description }) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurface) }
    }
}
