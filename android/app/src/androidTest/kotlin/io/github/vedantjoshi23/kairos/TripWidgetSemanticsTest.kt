package io.github.vedantjoshi23.kairos

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertTouchWidthIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.vedantjoshi23.kairos.core.designsystem.KairosTheme
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The layout rework through Compose semantics (Law 14): the collapsed trip widget reads as one
 * line, keeps "End trip" one tap away at 48 dp, expands and collapses, and the search bar works
 * during a trip (slice S1).
 */
@RunWith(AndroidJUnit4::class)
class TripWidgetSemanticsTest {
    @get:Rule val rule = createComposeRule()

    private val text = TripWidgetText.single("Ankleshwar", 4_300.0, CardAlarms(listOf(2_000.0)))

    private fun slot(fontScale: Float = 1f, onEnd: () -> Unit = {}) {
        rule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                KairosTheme {
                    var expanded by remember { mutableStateOf(false) }
                    TripSlot(expanded, { expanded = it }, text, onEnd) { onCollapse ->
                        TripCard(label = "Ankleshwar", distanceM = 4_300.0, alarms = CardAlarms(listOf(2_000.0)), onEnd = onEnd, developer = null, onCollapse = onCollapse)
                    }
                }
            }
        }
    }

    @Test fun collapsedWidgetReadsAsOneLineWithTwoActions() {
        slot()
        rule.onNodeWithContentDescription(text.description).assertExists()
        rule.onNodeWithContentDescription("End trip").assertHasClickAction().assertTouchHeightIsEqualTo(48.dp).assertTouchWidthIsEqualTo(48.dp)
        rule.onNodeWithContentDescription("Show trip details").assertHasClickAction().assertTouchHeightIsEqualTo(48.dp)
    }

    @Test fun endTripIsOneTapAwayAndStillConfirms() {
        var ended = 0
        slot(onEnd = { ended++ })
        rule.onNodeWithContentDescription("End trip").performClick()
        rule.onNodeWithText("End this trip?").assertExists()
        rule.onNodeWithText("End trip").performClick()
        rule.runOnIdle { assertEquals(1, ended) }
    }

    @Test fun expandsToTheFullCardAndCollapsesAgain() {
        slot()
        rule.onNodeWithContentDescription("Show trip details").performClick()
        rule.onNodeWithText("End trip").assertExists()
        rule.onNodeWithContentDescription("Hide trip details").performClick()
        rule.onNodeWithContentDescription(text.description).assertExists()
    }

    @Test fun at200PercentFontTheActionsStayReachable() {
        slot(fontScale = 2f)
        rule.onNodeWithContentDescription("End trip").assertHasClickAction()
        rule.onNodeWithContentDescription("Show trip details").performClick()
        rule.onNodeWithText("End trip").assertExists()
    }

    @Test fun theSearchBarIsEnabledAndOpensSearch() {
        var opened = 0
        rule.setContent { KairosTheme { MapSearchBar(TravelMode.RAIL, onClick = { opened++ }) } }
        rule.onNodeWithContentDescription(SearchCopy.placeholder(TravelMode.RAIL)).assertIsEnabled().performClick()
        rule.runOnIdle { assertEquals(1, opened) }
    }
}
