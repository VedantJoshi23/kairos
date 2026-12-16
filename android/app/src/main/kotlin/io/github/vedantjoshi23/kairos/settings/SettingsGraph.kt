@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.vedantjoshi23.kairos.settings

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.net.Uri
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import io.github.vedantjoshi23.kairos.MapSettings
import io.github.vedantjoshi23.kairos.core.designsystem.KairosIcons
import io.github.vedantjoshi23.kairos.feature.location.api.ConsentApi
import io.github.vedantjoshi23.kairos.feature.map.domain.SkinMeta
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.roundToInt

/**
 * Everything the Settings screens need, supplied by the composition root (UX-BRIEF §3.9).
 * [reduceMotion] is captured for the route transitions (transition lambdas are not
 * composable): true when the in-app toggle is on or the system animator scale is 0.
 */
class SettingsDeps(
    val settings: MapSettings,
    val consent: ConsentApi,
    val catalog: List<SkinMeta>,
    val defaultSkin: String,
    val prefers2D: Boolean,
    val tripActive: StateFlow<Boolean>,
    val versionName: String,
    val versionCode: Int,
    val isDebug: Boolean,
    val reduceMotion: Boolean = false,
) {
    /** "Show the tour" (FEAT-GUIDED-TOUR): asks the map to start the tour and returns to it. */
    var onShowTour: () -> Unit = {}
}

/** Settings routes (UX-BRIEF §3 navigation). */
object SettingsRoutes {
    const val ROOT = "settings"
    const val STYLE = "settings/style"
    const val ABOUT = "settings/about"
    const val LICENCES = "settings/licences"
    const val CRASH = "settings/crash"
}

internal object Links {
    /**
     * The policy page on the project's GitHub Pages site (docs/pages/privacy). It is published at
     * release (docs/release/RELEASE-CHECKLIST.md, "Part C"); until then this link is a 404, which
     * is acceptable for test builds only.
     */
    const val PRIVACY_POLICY = "https://vedantjoshi23.github.io/kairos/privacy/"
    const val SOURCE = "https://github.com/VedantJoshi23/kairos"
}

// Material 3 easing (UX-BRIEF §1.8).
private val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
private val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)

/** The 30 dp shared-axis shift in px; transition lambdas have no Density in scope. */
private fun shiftPx(): Int = (30 * Resources.getSystem().displayMetrics.density).roundToInt()

/**
 * Registers every Settings route. Push and pop use a shared-axis X transition
 * (30 dp shift and fade, 300 ms), with durations 0 under reduced motion (UX-BRIEF §1.8).
 */
fun NavGraphBuilder.settingsGraph(nav: NavController, deps: SettingsDeps) {
    val ms: () -> Int = { if (deps.reduceMotion) 0 else 300 }
    val enter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition? = {
        slideInHorizontally(tween(ms(), easing = EmphasizedDecelerate)) { shiftPx() } +
            fadeIn(tween(ms(), easing = EmphasizedDecelerate))
    }
    val exit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition? = {
        slideOutHorizontally(tween(ms(), easing = EmphasizedAccelerate)) { -shiftPx() } +
            fadeOut(tween(ms(), easing = EmphasizedAccelerate))
    }
    val popEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition? = {
        slideInHorizontally(tween(ms(), easing = EmphasizedDecelerate)) { -shiftPx() } +
            fadeIn(tween(ms(), easing = EmphasizedDecelerate))
    }
    val popExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition? = {
        slideOutHorizontally(tween(ms(), easing = EmphasizedAccelerate)) { shiftPx() } +
            fadeOut(tween(ms(), easing = EmphasizedAccelerate))
    }
    val back: () -> Unit = { nav.popBackStack() }

    composable(SettingsRoutes.ROOT, enterTransition = enter, exitTransition = exit, popEnterTransition = popEnter, popExitTransition = popExit) {
        SettingsScreen(deps = deps, onBack = back, onNavigate = { route -> nav.navigate(route) })
    }
    composable(SettingsRoutes.STYLE, enterTransition = enter, exitTransition = exit, popEnterTransition = popEnter, popExitTransition = popExit) {
        MapStyleScreen(deps = deps, onBack = back)
    }
    composable(SettingsRoutes.ABOUT, enterTransition = enter, exitTransition = exit, popEnterTransition = popEnter, popExitTransition = popExit) {
        CreditsScreen(onBack = back)
    }
    composable(SettingsRoutes.LICENCES, enterTransition = enter, exitTransition = exit, popEnterTransition = popEnter, popExitTransition = popExit) {
        LicencesScreen(onBack = back)
    }
    composable(SettingsRoutes.CRASH, enterTransition = enter, exitTransition = exit, popEnterTransition = popEnter, popExitTransition = popExit) {
        CrashReportsScreen(onBack = back)
    }
}

/** Shares [text] through the system chooser (ACTION_SEND text/plain); always user-initiated. */
fun shareText(context: Context, text: String, title: String? = null) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    val chooser = Intent.createChooser(send, title)
    if (context !is Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(chooser) }
}

/** Opens [url] in a browser. False when no app can open it. */
internal fun openUrl(context: Context, url: String): Boolean = runCatching {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}.isSuccess

/** Full-screen settings page: LargeTopAppBar with a back arrow, elevation level 0 (UX-BRIEF §1.6, §3.9). */
@Composable
internal fun SettingsScaffold(
    title: String,
    onBack: () -> Unit,
    snackbar: SnackbarHostState? = null,
    scrollable: Boolean = true,
    bottomBar: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            LargeTopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(KairosIcons.ArrowBack, contentDescription = "Back") }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        bottomBar = bottomBar,
        snackbarHost = { if (snackbar != null) SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val scroll = rememberScrollState()
            Column(
                if (scrollable) Modifier.fillMaxSize().verticalScroll(scroll) else Modifier.fillMaxSize(),
                content = content,
            )
        }
    }
}

/** Section header: labelLarge in primary, 24 dp above (UX-BRIEF §3.9). */
@Composable
internal fun SectionHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp).semantics { heading() },
    )
}

/** A settings list row, at least 56 dp tall. */
@Composable
internal fun SettingRow(
    headline: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    leading: ImageVector? = null,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
) {
    val supportingSlot: (@Composable () -> Unit)? = if (supporting == null) null else slot { Text(supporting) }
    val leadingSlot: (@Composable () -> Unit)? = if (leading == null) null else slot { Icon(leading, contentDescription = null) }
    val disabled = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    ListItem(
        headlineContent = { Text(headline) },
        supportingContent = supportingSlot,
        leadingContent = leadingSlot,
        trailingContent = trailing,
        colors = if (enabled) {
            ListItemDefaults.colors()
        } else {
            ListItemDefaults.colors(
                headlineColor = disabled,
                supportingColor = disabled,
                leadingIconColor = disabled,
            )
        },
        modifier = modifier.heightIn(min = 56.dp),
    )
}

/** Types a lambda as a composable slot. */
internal fun slot(content: @Composable () -> Unit): @Composable () -> Unit = content

/** A row whose whole surface toggles a Switch (one TalkBack node, role Switch). */
@Composable
internal fun SwitchRow(
    headline: String,
    supporting: String?,
    checked: Boolean,
    enabled: Boolean = true,
    leading: ImageVector? = null,
    onChange: (Boolean) -> Unit,
) {
    SettingRow(
        headline = headline,
        supporting = supporting,
        leading = leading,
        enabled = enabled,
        trailing = { Switch(checked = checked, onCheckedChange = null, enabled = enabled) },
        modifier = Modifier.toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange),
    )
}

/** Remembered snackbar state for a settings page (toasts are banned, UX-BRIEF §3.10). */
@Composable
internal fun rememberSnackbar(): SnackbarHostState = remember { SnackbarHostState() }
