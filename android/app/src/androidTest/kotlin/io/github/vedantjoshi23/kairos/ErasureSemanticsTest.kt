package io.github.vedantjoshi23.kairos

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.vedantjoshi23.kairos.core.designsystem.KairosTheme
import io.github.vedantjoshi23.kairos.erasure.ErasureOutcome
import io.github.vedantjoshi23.kairos.erasure.ErasurePart
import io.github.vedantjoshi23.kairos.erasure.ErasureScope
import io.github.vedantjoshi23.kairos.settings.DELETE_HISTORY
import io.github.vedantjoshi23.kairos.settings.ERASE_ALL
import io.github.vedantjoshi23.kairos.settings.ErasureResultDialog
import io.github.vedantjoshi23.kairos.settings.ErasureRows
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Settings › Privacy erasure rows through Compose semantics (FEAT-LOCAL-ERASURE; Law 6; Law 14;
 * STD-ACCESSIBILITY rules 1-2): labelled button rows of at least 48 dp, a confirmation before
 * anything is erased, both rows off with the reason while a trip runs (Law 1), and every action
 * still reachable at 200% font.
 */
@RunWith(AndroidJUnit4::class)
class ErasureSemanticsTest {
    @get:Rule val rule = createComposeRule()

    private val confirmed = mutableListOf<ErasureScope>()

    private fun rows(tripActive: Boolean = false, busy: Boolean = false, fontScale: Float = 1f) {
        rule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                KairosTheme { Column { ErasureRows(tripActive, busy) { confirmed += it } } }
            }
        }
    }

    @Test fun bothRowsAreLabelledButtonsOfAtLeast48Dp() {
        rows()
        listOf(DELETE_HISTORY, ERASE_ALL).forEach { label ->
            rule.onNodeWithText(label)
                .assertHasClickAction()
                .assertIsEnabled()
                .assertHeightIsAtLeast(48.dp)
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        }
    }

    @Test fun cancellingTheConfirmationErasesNothing() {
        rows()
        rule.onNodeWithText(DELETE_HISTORY).performClick()
        rule.onNodeWithText("Delete trip history?").assertExists()
        rule.onNodeWithText("Cancel").performClick()
        rule.onNodeWithText("Delete trip history?").assertDoesNotExist()
        rule.runOnIdle { assertEquals(emptyList<ErasureScope>(), confirmed) }
    }

    @Test fun acceptingTheConfirmationErasesTheHistory() {
        rows()
        rule.onNodeWithText(DELETE_HISTORY).performClick()
        rule.onNodeWithText("Delete").assertIsDisplayed().performClick()
        rule.runOnIdle { assertEquals(listOf(ErasureScope.TRIP_HISTORY), confirmed) }
    }

    @Test fun eraseAllAsksFirstAndSaysWhatItRemoves() {
        rows()
        rule.onNodeWithText(ERASE_ALL).performClick()
        rule.onNodeWithText("Erase all data?").assertExists()
        rule.onNodeWithText("It can't be undone", substring = true).assertExists()
        rule.onNodeWithText("Erase").assertIsEnabled().performClick()
        rule.runOnIdle { assertEquals(listOf(ErasureScope.ALL_DATA), confirmed) }
    }

    @Test fun whileATripRunsBothRowsAreOffAndSayWhy() {
        rows(tripActive = true)
        rule.onNodeWithText(DELETE_HISTORY).assertIsNotEnabled()
        rule.onNodeWithText(ERASE_ALL).assertIsNotEnabled()
        rule.onAllNodesWithText("End your trip first", substring = true).assertCountEquals(2)
        rule.onNodeWithText(ERASE_ALL).performClick()
        rule.onNodeWithText("Erase all data?").assertDoesNotExist()
    }

    @Test fun aTripStartingBehindTheDialogTurnsItsConfirmOff() {
        var trip by mutableStateOf(false)
        rule.setContent { KairosTheme { Column { ErasureRows(trip, false) { confirmed += it } } } }
        rule.onNodeWithText(ERASE_ALL).performClick()
        rule.runOnIdle { trip = true }
        rule.onNodeWithText("Erase").assertIsNotEnabled()
        rule.runOnIdle { assertEquals(emptyList<ErasureScope>(), confirmed) }
    }

    @Test fun whileErasingBothRowsAreOff() {
        rows(busy = true)
        rule.onNodeWithText(DELETE_HISTORY).assertIsNotEnabled()
        rule.onAllNodesWithText("Erasing…", substring = true).assertCountEquals(2)
    }

    @Test fun at200PercentFontTheConfirmationKeepsBothActions() {
        rows(fontScale = 2f)
        rule.onNodeWithText(ERASE_ALL).performClick()
        rule.onNodeWithText("Erase").assertIsDisplayed().assertTouchHeightIsEqualTo(48.dp)
        rule.onNodeWithText("Cancel").assertIsDisplayed().assertTouchHeightIsEqualTo(48.dp)
    }

    @Test fun completeIsOnlyEverShownForADoneErasure() {
        var outcome by mutableStateOf<ErasureOutcome>(ErasureOutcome.Done)
        rule.setContent { KairosTheme { ErasureResultDialog(ErasureScope.ALL_DATA, outcome) {} } }
        rule.onNodeWithText("All data erased").assertExists()
        rule.runOnIdle { outcome = ErasureOutcome.Incomplete(listOf(ErasurePart.CONSENT)) }
        rule.onNodeWithText("All data erased").assertDoesNotExist()
        rule.onNodeWithText("Not finished yet").assertExists()
        rule.onNodeWithText("location consent", substring = true).assertExists()
        rule.runOnIdle { outcome = ErasureOutcome.Blocked }
        rule.onNodeWithText("A trip is running").assertExists()
        rule.onNodeWithText("OK").assertIsDisplayed().assertTouchHeightIsEqualTo(48.dp)
    }
}
