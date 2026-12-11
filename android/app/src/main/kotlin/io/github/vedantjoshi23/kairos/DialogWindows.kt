package io.github.vedantjoshi23.kairos

import android.os.Build
import android.view.WindowManager
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat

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

private fun isSystemInDarkThemeFor(background: Color): Boolean = background.luminance() < 0.5f
