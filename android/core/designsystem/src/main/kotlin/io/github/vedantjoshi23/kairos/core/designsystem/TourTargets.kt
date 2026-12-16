package io.github.vedantjoshi23.kairos.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned

/** The keys the home map's controls report under (FEAT-GUIDED-TOUR §2); shared by `feature/map/ui` and `app/`. */
object TourKeys {
    const val SEARCH = "search"
    const val PIN = "pin"
    const val STYLE = "style"
    const val MODE = "mode"
    const val LOCATE = "locate"
    const val SETTINGS = "settings"
}

/** Where each tagged control is laid out, in root coordinates. A control that leaves composition is removed. */
class TourTargets {
    val bounds = mutableStateMapOf<String, Rect>()
}

/** Null outside the app's map (previews, other screens): [tourTarget] then does nothing. */
val LocalTourTargets = staticCompositionLocalOf<TourTargets?> { null }

/** Reports this control's bounds under [key] to the [TourTargets] in scope. No effect when there is none. */
fun Modifier.tourTarget(key: String): Modifier = composed {
    val targets = LocalTourTargets.current
    if (targets == null) {
        Modifier
    } else {
        DisposableEffect(targets, key) { onDispose { targets.bounds.remove(key) } }
        Modifier.onGloballyPositioned { coordinates -> reportBounds(targets, key, coordinates.boundsInRoot()) }
    }
}

private fun reportBounds(targets: TourTargets, key: String, rect: Rect) {
    if (targets.bounds[key] != rect) targets.bounds[key] = rect
}

/**
 * One tooltip step. A null [key] means "the map centre" (the long-press demo), which has no control.
 */
data class TourStep(val key: String?, val title: String, val body: String)

/** The steps this run shows: those with no control, or whose control is laid out (FEAT-GUIDED-TOUR §3). */
fun visibleTourSteps(steps: List<TourStep>, laidOut: Set<String>): List<TourStep> =
    steps.filter { it.key == null || it.key in laidOut }

@Composable
internal fun isDarkSurface(): Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.5f
