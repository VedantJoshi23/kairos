package io.github.vedantjoshi23.kairos

import android.view.Window
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.luminance
import androidx.core.view.WindowCompat
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState

/**
 * Off the map (Settings), the status- and navigation-bar icons follow the app theme, not the
 * last skin: a dark skin left white icons on the light Settings background (QA F4). The map
 * sets them from its skin itself (UX-BRIEF §1.3 rule 4).
 */
@Composable
internal fun SystemBarsOffTheMap(nav: NavHostController, window: Window, mapRoute: String) {
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: return
    if (route == mapRoute) return
    val light = MaterialTheme.colorScheme.background.luminance() >= 0.5f
    SideEffect {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = light
            isAppearanceLightNavigationBars = light
        }
    }
}

/** Status-bar icons follow the skin under them (UX-BRIEF §1.3 rule 4). */
internal fun applyBarAppearance(window: Window, lightMap: Boolean) {
    WindowCompat.getInsetsController(window, window.decorView).apply {
        isAppearanceLightStatusBars = lightMap
        isAppearanceLightNavigationBars = lightMap
    }
}
