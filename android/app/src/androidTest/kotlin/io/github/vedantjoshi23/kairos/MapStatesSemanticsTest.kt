package io.github.vedantjoshi23.kairos

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.vedantjoshi23.kairos.core.designsystem.KairosTheme
import kotlinx.coroutines.flow.MutableSharedFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * UX-17 and UX-18 through Compose semantics (Law 14): each location state says itself in words,
 * the ones that can be acted on are 48 dp buttons, the ones that can't have no click action, and
 * the offline pill appears at once and goes a second after the network returns.
 */
@RunWith(AndroidJUnit4::class)
class MapStatesSemanticsTest {
    @get:Rule val rule = createComposeRule()

    @Suppress("LongParameterList")
    private fun chip(state: LocationState, fontScale: Float = 1f, onEnable: () -> Unit = {}, onPrecise: () -> Unit = {}, onUpdate: (() -> Unit)? = {}, onNotNow: () -> Unit = {}) {
        rule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                KairosTheme { LocationStateChip(state, onEnable, onPrecise, onUpdate, onNotNow) }
            }
        }
    }

    @Test fun noPermissionOffersToEnableAndTheOkStateSaysNothing() {
        var enabled = 0
        chip(LocationState.NO_PERMISSION, onEnable = { enabled++ })
        rule.onNodeWithText("Location off · Enable").assertHasClickAction().assertTouchHeightIsEqualTo(48.dp).performClick()
        rule.runOnIdle { assertEquals(1, enabled) }
    }

    @Test fun okShowsNothing() {
        chip(LocationState.OK)
        rule.onNodeWithText("Location off · Enable").assertDoesNotExist()
        rule.onNodeWithText("Finding your location…").assertDoesNotExist()
    }

    @Test fun approximateOnlyOffersToMakeItPreciseAtTwoHundredPercentFont() {
        var precise = 0
        chip(LocationState.APPROXIMATE_ONLY, fontScale = 2f, onPrecise = { precise++ })
        rule.onNodeWithText("Approximate location · Make precise").assertHasClickAction().performClick()
        rule.runOnIdle { assertEquals(1, precise) }
    }

    @Test fun theApproximateChipHasANotNowThatIsA48dpButton() {
        var notNow = 0
        chip(LocationState.APPROXIMATE_ONLY, onNotNow = { notNow++ })
        rule.onNodeWithText("Not now").assertHasClickAction().assertTouchHeightIsEqualTo(48.dp).performClick()
        rule.runOnIdle { assertEquals(1, notNow) }
    }

    @Test fun waitingIsAnnouncedAndHasNothingToTap() {
        chip(LocationState.WAITING)
        rule.onNodeWithText("Finding your location…").assertExists().assertHasNoClickAction()
    }

    @Test fun staleOffATripOffersAnUpdateAndOnATripOnlyInforms() {
        var updated = 0
        chip(LocationState.STALE, onUpdate = { updated++ })
        rule.onNodeWithText("Location is out of date · Update").assertHasClickAction().performClick()
        rule.runOnIdle { assertEquals(1, updated) }
    }

    @Test fun staleOnATripHasNoButton() {
        chip(LocationState.STALE, onUpdate = null)
        rule.onNodeWithText("Location is out of date").assertExists().assertHasNoClickAction()
    }

    @Test fun theOfflinePillShowsAtOnceAndHidesAfterTheNetworkReturns() {
        val network = MutableSharedFlow<Boolean>(replay = 1)
        rule.setContent { KairosTheme { OfflineIndicator(network) } }
        rule.onNodeWithText(OFFLINE_PILL_TEXT).assertDoesNotExist()
        rule.runOnIdle { network.tryEmit(false) }
        rule.waitUntil(2_000) { rule.onAllNodesWithTextCount(OFFLINE_PILL_TEXT) == 1 }
        rule.runOnIdle { network.tryEmit(true) }
        // Still there inside the one second, gone shortly after.
        rule.onNodeWithText(OFFLINE_PILL_TEXT).assertExists()
        rule.waitUntil(4_000) { rule.onAllNodesWithTextCount(OFFLINE_PILL_TEXT) == 0 }
    }

    private fun ComposeContentTestRule.onAllNodesWithTextCount(text: String): Int =
        onAllNodesWithText(text).fetchSemanticsNodes().size
}
