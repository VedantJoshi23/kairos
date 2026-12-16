package io.github.vedantjoshi23.kairos

import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import io.github.vedantjoshi23.kairos.feature.location.ui.DisclosureScreen

/**
 * Makes the enclosing Dialog window cover the whole screen, edge-to-edge, so its content's
 * safeDrawing insets keep the sticky buttons above the gesture bar (EVD-057).
 */
@Composable
internal fun FullScreenDialogWindow() {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window ?: return
    val light = !isSystemInDarkThemeFor(MaterialTheme.colorScheme.background)
    SideEffect {
        window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)
        window.attributes = window.attributes.apply {
            if (Build.VERSION.SDK_INT >= 28) layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            // Dialog windows fit the status bar by default: the window then starts below it while
            // the content keeps full height, pushing the bottom buttons off-screen (EVD-057).
            if (Build.VERSION.SDK_INT >= 30) {
                fitInsetsTypes = 0
                fitInsetsSides = 0
            }
        }
        @Suppress("DEPRECATION")
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        @Suppress("DEPRECATION")
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = light
            isAppearanceLightNavigationBars = light
        }
    }
}

/** A sheet is its own window: its status-bar icons follow the app theme, not the skin below. */
@Composable
internal fun SheetBarsFollowTheme() {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window ?: return
    val light = !isSystemInDarkThemeFor(MaterialTheme.colorScheme.background)
    SideEffect {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = light
            isAppearanceLightNavigationBars = light
        }
    }
}

/** A sheet over a clear map (no scrim): its status-bar icons follow the map's brightness, as the map's own do (UX-BRIEF §1.3 rule 4). */
@Composable
internal fun SheetBarsOverMap(mapLight: Boolean) {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window ?: return
    SideEffect {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = mapLight
            isAppearanceLightNavigationBars = mapLight
        }
    }
}

private fun isSystemInDarkThemeFor(background: Color): Boolean = background.luminance() < 0.5f

/** The map credits (R11), from the attribution pill. */
@Composable
internal fun MapCreditsDialog(onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Map credits") },
        text = { Text("Map data © OpenStreetMap contributors, ODbL.\nTiles by OpenFreeMap. Schema by OpenMapTiles.") },
        confirmButton = { TextButton(onClick = onClose) { Text("Close") } },
    )
}

/** Android stopped showing the permission prompt (FEAT-LOCATION-CONSENT §7): the way to its settings. */
@Composable
internal fun LocationPermissionOffDialog(onClose: () -> Unit, onOpenSettings: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Location permission is off") },
        text = { Text("Turn it on for Kairos in Android settings to use alarms and locate me.") },
        confirmButton = {
            TextButton(onClick = {
                onClose()
                onOpenSettings()
            }) { Text("Open settings") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Not now") } },
    )
}

/**
 * The prominent location disclosure in its own full-screen window, so it is always on top, even
 * over the arm-trip sheet (STD-COMPLIANCE rule 2; EVD-057). Back or outside = [onDecline].
 */
@Composable
internal fun DisclosureDialog(onAccept: () -> Unit, onDecline: () -> Unit) {
    Dialog(
        onDismissRequest = onDecline,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false, dismissOnClickOutside = false),
    ) {
        FullScreenDialogWindow()
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            DisclosureScreen(onAccept = onAccept, onDecline = onDecline)
        }
    }
}
