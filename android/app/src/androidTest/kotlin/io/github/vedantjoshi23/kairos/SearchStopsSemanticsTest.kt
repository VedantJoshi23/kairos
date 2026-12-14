package io.github.vedantjoshi23.kairos

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.vedantjoshi23.kairos.core.designsystem.KairosTheme
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.trip.domain.PlanRules
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Search stops (slice S1) through Compose semantics (Law 14; STD-ACCESSIBILITY rules 1-2): the
 * place card during a trip offers "Add as stop N" and never 'Wake me here', is off at 10 stops
 * with the reason, closes, and keeps its actions at 200% font; a stop that never reaches the trip
 * is reported in a dialog (Law 1).
 */
@RunWith(AndroidJUnit4::class)
class SearchStopsSemanticsTest {
    @get:Rule val rule = createComposeRule()

    private val place = PickedPlace(LatLng(19.0760, 72.8777), "Grocer A")

    private fun card(stops: Int, fontScale: Float = 1f, onAdd: () -> Unit = {}, onClose: () -> Unit = {}) {
        rule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                KairosTheme { TripPlaceCard(place, 1_250.0, stops, onAddStop = onAdd, onClose = onClose) }
            }
        }
    }

    @Test fun thePlaceCardAddsTheNextStopAndNeverReplacesTheTrip() {
        var added = 0
        card(stops = 2, onAdd = { added++ })
        rule.onNodeWithText("Grocer A").assertExists()
        rule.onNodeWithText("1.3 km away in a straight line", substring = true).assertExists()
        rule.onNodeWithContentDescription("Add Grocer A to this trip as stop 3").assertIsEnabled().assertTouchHeightIsEqualTo(56.dp).performClick()
        rule.onNodeWithText("Wake me here").assertDoesNotExist()
        rule.runOnIdle { assertEquals(1, added) }
    }

    @Test fun atTenStopsAddIsOffAndSaysWhy() {
        card(stops = 10)
        rule.onNodeWithContentDescription("Add Grocer A to this trip as stop 11").assertIsNotEnabled()
        rule.onNodeWithText(PlanRules.STOPS_CAP_TEXT).assertExists()
    }

    @Test fun closeIsA48dpTarget() {
        var closed = 0
        card(stops = 1, onClose = { closed++ })
        rule.onNodeWithContentDescription("Close place").assertHasClickAction().assertTouchHeightIsEqualTo(48.dp).performClick()
        rule.runOnIdle { assertEquals(1, closed) }
    }

    @Test fun at200PercentFontAddStaysReachable() {
        card(stops = 1, fontScale = 2f)
        rule.onNodeWithContentDescription("Add Grocer A to this trip as stop 2").assertHasClickAction()
    }

    @Test fun aStopThatNeverReachesTheTripIsReported() {
        val state = ErrandUiState()
        rule.setContent { KairosTheme { StopAddCheck(state) } }
        // No trip is running here, so the stop can't land: after the check's wait, the dialog says so.
        rule.runOnIdle { state.awaitingStop = AwaitedStop("B", "Grocer A", alarms = 1) }
        rule.mainClock.advanceTimeBy(6_000)
        rule.waitUntil(timeoutMillis = 15_000) { state.addFailure != null }
        rule.onNodeWithText("Stop not added").assertExists()
        rule.onNodeWithText(TripPlaceText.notAdded("Grocer A")).assertExists()
        rule.onNodeWithText("OK").performClick()
        rule.runOnIdle { assertEquals(null, state.addFailure) }
    }
}
