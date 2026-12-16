package io.github.vedantjoshi23.kairos

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.vedantjoshi23.kairos.core.designsystem.KairosTheme
import io.github.vedantjoshi23.kairos.feature.map.ui.SheetCover
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The sheet handle row (bug-bash items 4 and 12): the expand button shares the handle's row instead of floating above a
 * gap, and the sheet reports how much of the screen it covers, so the map's credit can ride above it.
 */
@RunWith(AndroidJUnit4::class)
class SheetHandleSemanticsTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun show(cover: SheetCover, expansion: FormSheetExpansion) = rule.setContent {
        KairosTheme {
            Box(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxWidth().height(600.dp)) {
                    SheetHandle(cover, expansion)
                    FormSheetBody(expansion) { Box(Modifier.fillMaxSize()) }
                }
            }
        }
    }

    @Test fun expandButtonSitsInTheHandleRowAndToggles() {
        val expansion = FormSheetExpansion()
        show(SheetCover(), expansion)
        rule.onNodeWithText("Expand form").assertExists().performClick()
        rule.onNodeWithText("Show map").assertExists()
    }

    @Test fun theSheetReportsItsCover() {
        val cover = SheetCover()
        show(cover, FormSheetExpansion())
        rule.waitForIdle()
        assertTrue("cover was ${cover.px}", cover.px > 0)
    }

    /** DIV-029 L1: with under 44 dp of map above the sheet the handle row carries the credit and it opens the dialog. */
    @Test fun creditButtonShowsOnlyWhenTheMapCreditIsNotLifted() {
        var opened = 0
        val cover = SheetCover().also { it.onShowCredits = { opened++ } }
        show(cover, FormSheetExpansion())
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Map credits").assertExists().assertTouchHeightIsEqualTo(48.dp).performClick()
        assertEquals(1, opened)
        cover.creditLifted = true
        rule.waitForIdle()
        rule.onAllNodesWithContentDescription("Map credits").assertCountEquals(0)
    }
}
