package io.github.vedantjoshi23.kairos

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.vedantjoshi23.kairos.core.designsystem.KairosTheme
import io.github.vedantjoshi23.kairos.core.designsystem.LocalTourTargets
import io.github.vedantjoshi23.kairos.core.designsystem.Spotlight
import io.github.vedantjoshi23.kairos.core.designsystem.TourStep
import io.github.vedantjoshi23.kairos.core.designsystem.TourTargets
import io.github.vedantjoshi23.kairos.core.designsystem.tourTarget
import io.github.vedantjoshi23.kairos.core.designsystem.visibleTourSteps
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * FEAT-GUIDED-TOUR: the spotlight overlay in isolation, with real tagged controls. It proves the
 * step flow, that taps are consumed (Law 3: nothing under the overlay can be reached, so the tour
 * can open no consent, location, search or menu), that a step with no laid-out control is skipped,
 * that reduced motion leaves no infinite animation, and the welcome card's two actions.
 */
@RunWith(AndroidJUnit4::class)
class GuidedTourTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val steps = listOf(
        TourStep("a", "Alpha", "First body."),
        TourStep(null, "Centre", "Second body."),
        TourStep("b", "Beta", "Third body."),
    )
    private var index by mutableIntStateOf(0)
    private var skipped = 0
    private var finished = 0
    private var underClicks = 0

    @Composable
    private fun Harness() {
        val targets = remember { TourTargets() }
        CompositionLocalProvider(LocalTourTargets provides targets) {
            Box(Modifier.fillMaxSize()) {
                Button(onClick = { underClicks++ }, modifier = Modifier.align(Alignment.Center).size(120.dp).tourTarget("a")) { Text("Under") }
                Button(onClick = { underClicks++ }, modifier = Modifier.align(Alignment.TopStart).tourTarget("b")) { Text("B") }
                val shown = visibleTourSteps(steps, targets.bounds.keys)
                Spotlight(
                    steps = shown,
                    index = index,
                    onNext = { if (index + 1 >= shown.size) finished++ else index++ },
                    onBack = { if (index > 0) index-- },
                    onSkip = { skipped++ },
                    targets = targets,
                )
            }
        }
    }

    private fun start() {
        index = 0
        rule.setContent { KairosTheme(reduceMotion = true) { Harness() } }
        rule.waitForIdle()
    }

    @Test fun nextBackAndDoneWalkTheSteps() {
        start()
        rule.onNodeWithText("1 of 3", useUnmergedTree = true).assertExists()
        rule.onNodeWithText("Back").assertDoesNotExist()
        rule.onNodeWithText("Next").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("2 of 3", useUnmergedTree = true).assertExists()
        rule.onNodeWithText("Back").assertExists()
        rule.onNodeWithText("Next").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("3 of 3", useUnmergedTree = true).assertExists()
        rule.onNodeWithText("Next").assertDoesNotExist()
        rule.onNodeWithText("Back").performClick()
        rule.waitForIdle()
        assertEquals(1, index)
        rule.onNodeWithText("Next").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Done").performClick()
        assertEquals(1, finished)
    }

    @Test fun skipTourEndsIt() {
        start()
        rule.onNodeWithText("Skip tour").performClick()
        assertEquals(1, skipped)
    }

    @Test fun theTooltipReadsStepTitleAndBody() {
        start()
        rule.onNodeWithContentDescription("Step 1 of 3. Alpha. First body.", useUnmergedTree = true).assertExists()
    }

    @Test fun aTapInsideTheSpotlightAdvancesAndDoesNotReachTheControl() {
        start()
        rule.onRoot().performTouchInput { click(center) }
        rule.waitForIdle()
        assertEquals(1, index)
        assertEquals(0, underClicks)
    }

    @Test fun aStepWhoseControlIsNotLaidOutIsSkippedAndTheCountFollows() {
        val all = listOf(TourStep("a", "A", ""), TourStep(null, "C", ""), TourStep("b", "B", ""))
        assertEquals(listOf("A", "C", "B"), visibleTourSteps(all, setOf("a", "b")).map { it.title })
        assertEquals(listOf("A", "C"), visibleTourSteps(all, setOf("a")).map { it.title })
        assertEquals(listOf("C"), visibleTourSteps(all, emptySet()).map { it.title })
    }

    @Test fun reducedMotionLeavesNoInfiniteAnimation() {
        val centre = listOf(TourStep(null, "Or drop a pin", "Long-press anywhere."))
        rule.setContent {
            KairosTheme(reduceMotion = true) {
                Spotlight(centre, 0, onNext = {}, onBack = {}, onSkip = {}, targets = remember { TourTargets() })
            }
        }
        // With a pulse or demo loop running, the test clock would never go idle.
        rule.waitForIdle()
        rule.onNodeWithText("Done").assertExists()
    }

    @Test fun theWelcomeCardOffersGotItAndShowMeAround() {
        var dismissed = 0
        var toured = 0
        rule.setContent { KairosTheme(reduceMotion = true) { WelcomeCard(onDismiss = { dismissed++ }, onTour = { toured++ }) } }
        rule.onNodeWithText("Got it").assertExists()
        rule.onNodeWithText("Show me around").performClick()
        assertEquals(1, toured)
        assertEquals(0, dismissed)
        rule.onNodeWithText("Got it").performClick()
        assertEquals(1, dismissed)
    }
}
