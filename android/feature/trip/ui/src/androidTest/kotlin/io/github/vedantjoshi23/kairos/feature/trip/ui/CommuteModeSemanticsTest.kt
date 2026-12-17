package io.github.vedantjoshi23.kairos.feature.trip.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertTouchWidthIsEqualTo
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.vedantjoshi23.kairos.core.designsystem.KairosTheme
import io.github.vedantjoshi23.kairos.feature.trip.domain.PreflightFinding
import io.github.vedantjoshi23.kairos.feature.trip.domain.PreflightInput
import io.github.vedantjoshi23.kairos.feature.trip.domain.PreflightItem
import io.github.vedantjoshi23.kairos.feature.trip.domain.Severity
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * FEAT-COMMUTE-MODE §3 (slice M1a; R22; Law 14): the first-planning chooser, the top-row mode
 * button and its menu, and the arm form's preselect and hints, through Compose semantics.
 */
@RunWith(AndroidJUnit4::class)
class CommuteModeSemanticsTest {
    @get:Rule val rule = createComposeRule()

    private val labels = listOf("Walk", "Cycle", "Road", "Rail")

    private fun show(fontScale: Float = 1f, content: @Composable () -> Unit) = rule.setContent {
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale)) {
            KairosTheme { content() }
        }
    }

    private fun armContext(tripDistanceM: Double? = 80_000.0) = ArmContext(
        tripDistanceM = tripDistanceM,
        preflight = { smallest ->
            PreflightInput(
                disclosureRecorded = true, locationPermissionGranted = true, systemLocationOn = true,
                fixSourceAvailable = true, preciseGranted = true, reportedAccuracyM = null,
                notificationsGranted = true, alarmVolume = 16, alarmVolumeMax = 16, fullScreenIntentAvailable = true,
                smallestRadiusM = smallest,
            )
        },
    )

    @Test
    fun chooserOffersFourChipsWithNothingPreselected() {
        val picked = mutableListOf<TravelMode>()
        show { CommuteModeChooser(onSelect = { picked += it }) }
        rule.onNodeWithText("How are you travelling?").assertExists()
        labels.forEach { rule.onNodeWithText(it).assertIsNotSelected().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp) }
        rule.onNodeWithText("Rail").performClick()
        assertEquals(listOf(TravelMode.RAIL), picked)
    }

    @Test
    fun chooserIsOneRowAtNormalFontAnd2x2AtLargeFont() {
        // A typical phone's card width (the CI emulator's screen is only 320 dp, where one row would wrap "Cycle").
        show(fontScale = 1f) { Box(Modifier.requiredWidth(400.dp)) { CommuteModeChooser(onSelect = {}) } }
        val tops = labels.map { rule.onNodeWithText(it).getUnclippedBoundsInRoot().top }
        assertEquals("one row", 1, tops.distinct().size)
    }

    /** QA: in a narrow card at normal font, "Cycle" wrapped to "Cycl/e"; the chips go 2 x 2 instead. */
    @Test
    fun aNarrowChooserGoes2x2RatherThanBreakingALabel() {
        show(fontScale = 1f) { Box(Modifier.width(240.dp)) { CommuteModeChooser(onSelect = {}) } }
        labels.forEach { label ->
            val layout = mutableListOf<TextLayoutResult>()
            rule.onNodeWithText(label, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layout) }
            assertEquals("$label wrapped", 1, layout.single().lineCount)
            rule.onNodeWithText(label).assertHeightIsAtLeast(48.dp)
        }
        val b = labels.associateWith { rule.onNodeWithText(it).getUnclippedBoundsInRoot() }
        assertEquals(b.getValue("Walk").top, b.getValue("Cycle").top)
        assertTrue("second row below the first", b.getValue("Road").top > b.getValue("Walk").top)
    }

    @Test
    fun chooserReflowsTo2x2AtDoubleFont() {
        show(fontScale = 2f) { CommuteModeChooser(onSelect = {}) }
        val b = labels.associateWith { rule.onNodeWithText(it).getUnclippedBoundsInRoot() }
        assertEquals(b.getValue("Walk").top, b.getValue("Cycle").top)
        assertEquals(b.getValue("Road").top, b.getValue("Rail").top)
        assertTrue("second row below the first", b.getValue("Road").top > b.getValue("Walk").top)
        assertEquals(b.getValue("Walk").left, b.getValue("Road").left)
        labels.forEach { rule.onNodeWithText(it).assertHeightIsAtLeast(48.dp) }
    }

    @Test
    fun modeButtonIsLabelledAndItsMenuSelectsAMode() {
        var mode by mutableStateOf<TravelMode?>(TravelMode.RAIL)
        show { TravelModeButton(mode = mode, onSelect = { mode = it }) }
        rule.onNodeWithContentDescription("Travel mode: Rail. Double-tap to change.")
            .assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
            .performClick()
        labels.forEach { rule.onNodeWithText(it).assertHeightIsAtLeast(48.dp) }
        rule.onNodeWithText("Walk").performClick()
        rule.waitForIdle()
        assertEquals(TravelMode.WALK, mode)
        rule.onNodeWithContentDescription("Travel mode: Walk. Double-tap to change.").assertExists()
        rule.onAllNodesWithText("Cycle").assertCountEquals(0) // the menu closed after one tap
    }

    /** Slice M1b: on a Rail trip the card offers "Switch to walking", which changes the trip's mode to Walk. */
    @Test
    fun aRailTripCardOffersSwitchToWalking() {
        var mode by mutableStateOf(TravelMode.RAIL)
        show { TripModeSection(mode = mode, warnings = emptyList(), onChangeMode = { mode = it }) }
        rule.onNodeWithText("Switch to walking").assertHeightIsAtLeast(48.dp).performClick()
        rule.waitForIdle()
        assertEquals(TravelMode.WALK, mode)
        rule.onAllNodesWithText("Switch to walking").assertCountEquals(0) // not offered off Rail
    }

    /** K1: the mid-trip pre-flight findings show as warnings on the card, never as a block. */
    @Test
    fun midTripPreflightFindingsShowAsWarnings() {
        val findings = listOf(
            PreflightFinding(PreflightItem.NOTIFICATIONS, Severity.WARN),
            PreflightFinding(PreflightItem.ALARM_VOLUME, Severity.WARN),
        )
        show { TripModeSection(mode = TravelMode.WALK, warnings = findings, onChangeMode = {}) }
        rule.onNodeWithText("Allow notifications so the alarm can ring.").assertExists()
        rule.onNodeWithText("Alarm volume is low; vibration and the screen will still wake you.").assertExists()
        rule.onAllNodesWithContentDescription("Warning").assertCountEquals(2)
        rule.onAllNodesWithText("Switch to walking").assertCountEquals(0)
    }

    @Test
    fun modeButtonBeforeTheFirstChoice() {
        show { TravelModeButton(mode = null, onSelect = {}) }
        rule.onNodeWithContentDescription("Travel mode: not chosen. Double-tap to choose.").assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun armFormPreselectsTheRememberedModeAndShowsItsHints() {
        val changes = mutableListOf<TravelMode>()
        show { ArmTripSheet("Dropped pin", armContext(), initialMode = TravelMode.ROAD, onModeChange = { changes += it }, onStart = { _, _, _, _ -> }, onFix = {}, onCancel = {}) }
        rule.onNode(hasText("Road") and isSelectable()).assertIsSelected()
        rule.onNode(hasText("Rail") and isSelectable()).assertIsNotSelected()
        rule.onNodeWithText("Counts as arrived within 500 m on rail and road, because stops are rarely at the exact pin.").assertExists()
        rule.onNodeWithText("Suggested 8 km for road: buses and cars cover ground fast.").assertExists()
        // R3 sits behind the info icon.
        rule.onAllNodesWithText("If GPS drops", substring = true).assertCountEquals(0)
        // An M3 IconButton draws 40 dp; its touch target is the 48 dp that Law 14 asks for.
        rule.onNodeWithContentDescription("What happens if GPS drops").performScrollTo().assertTouchHeightIsEqualTo(48.dp).assertTouchWidthIsEqualTo(48.dp).performClick()
        rule.onNodeWithText("If GPS drops (tunnels), Kairos assumes you could be moving up to 130 km/h by road and warns you early.").assertExists()
        // Still editable; a change is remembered and the hints follow it.
        rule.onNode(hasText("Walk") and isSelectable()).performScrollTo().performClick()
        assertEquals(listOf(TravelMode.WALK), changes)
        rule.onNode(hasText("Walk") and isSelectable()).assertIsSelected()
        rule.onNodeWithText("Counts as arrived within 100 m walking or cycling.").assertExists()
        rule.onNodeWithText("If GPS drops (tunnels), Kairos assumes you could be moving up to 9 km/h on foot and warns you early.").assertExists()
        rule.onNodeWithText("Start trip").assertIsEnabled()
    }

    @Test
    fun armFormHasNoHiddenDefaultBeforeTheFirstChoice() {
        var started: TravelMode? = null
        val changes = mutableListOf<TravelMode>()
        show { ArmTripSheet("Dropped pin", armContext(), initialMode = null, onModeChange = { changes += it }, onStart = { m, _, _, _ -> started = m }, onFix = {}, onCancel = {}) }
        labels.forEach { rule.onNode(hasText(it) and isSelectable()).assertIsNotSelected() }
        rule.onAllNodesWithText("Counts as arrived", substring = true).assertCountEquals(0)
        rule.onNodeWithText("Start trip").assertIsNotEnabled()
        rule.onNode(hasText("Rail") and isSelectable()).performClick()
        assertEquals(listOf(TravelMode.RAIL), changes)
        rule.onNodeWithText("Start trip").assertIsEnabled().performClick()
        rule.waitForIdle()
        assertEquals(TravelMode.RAIL, started)
    }

    @Test
    fun armFormAtDoubleFontStillOffersEveryModeAt48dp() {
        show(fontScale = 2f) {
            var m by remember { mutableStateOf<TravelMode?>(TravelMode.CYCLE) }
            ArmTripSheet("Dropped pin", armContext(tripDistanceM = null), initialMode = m, onModeChange = { m = it }, onStart = { _, _, _, _ -> }, onFix = {}, onCancel = {})
        }
        labels.forEach { rule.onNode(hasText(it) and isSelectable()).assertHeightIsAtLeast(48.dp) }
        rule.onNode(hasText("Cycle") and isSelectable()).assertIsSelected()
        val walk = rule.onNode(hasText("Walk") and isSelectable()).getUnclippedBoundsInRoot()
        val road = rule.onNode(hasText("Road") and isSelectable()).getUnclippedBoundsInRoot()
        assertNotEquals("2 x 2 at large font", walk.top, road.top)
        rule.onNodeWithText("For cycling: suggestions stay within 0.5–3 km.").assertExists()
    }

    /** Bug 2: before the first fix the form starts at the mode's band, never 10 km; an untouched alarm then adopts the suggestion. */
    @Test
    fun untouchedFirstAlarmFollowsTheSuggestionOnceTheDistanceIsKnown() {
        var distance by mutableStateOf<Double?>(null)
        show { ArmTripSheet("Dropped pin", armContext(distance), initialMode = TravelMode.RAIL, onModeChange = {}, onStart = { _, _, _, _ -> }, onFix = {}, onCancel = {}) }
        rule.onNodeWithText("2 km").assertExists()
        rule.onAllNodesWithText("10 km").assertCountEquals(0)
        distance = 80_000.0
        rule.waitForIdle()
        rule.onNodeWithText("8 km").assertExists()
    }

    /** Bug 17: a 7.3 km trip with the location known is 2 km in Road and Rail (10% floored at the band), never 10 km. */
    @Test
    fun aShortRoadTripWithAKnownLocationDefaultsToTwoKm() {
        show { ArmTripSheet("Dropped pin", armContext(7_300.0), initialMode = TravelMode.ROAD, onModeChange = {}, onStart = { _, _, _, _ -> }, onFix = {}, onCancel = {}) }
        rule.onNodeWithText("2 km").assertExists()
        rule.onAllNodesWithText("10 km").assertCountEquals(0)
    }

    @Test
    fun aShortRailTripWithAKnownLocationDefaultsToTwoKm() {
        show { ArmTripSheet("Dropped pin", armContext(7_300.0), initialMode = TravelMode.RAIL, onModeChange = {}, onStart = { _, _, _, _ -> }, onFix = {}, onCancel = {}) }
        rule.onNodeWithText("2 km").assertExists()
        rule.onAllNodesWithText("10 km").assertCountEquals(0)
    }

    /** Bug 17: switching mode after the sheet is open (untouched alarm) follows the suggestion, never 10 km at 7.3 km. */
    @Test
    fun switchingModeOnAShortTripNeverShowsTenKm() {
        show {
            var m by remember { mutableStateOf<TravelMode?>(null) }
            ArmTripSheet("Dropped pin", armContext(7_300.0), initialMode = m, onModeChange = { m = it }, onStart = { _, _, _, _ -> }, onFix = {}, onCancel = {})
        }
        listOf("Road", "Rail", "Walk", "Cycle", "Road").forEach { label ->
            rule.onNode(hasText(label) and isSelectable()).performScrollTo().performClick()
            rule.waitForIdle()
            rule.onAllNodesWithText("10 km").assertCountEquals(0)
        }
        rule.onNodeWithText("2 km").assertExists()
    }

    @Test
    fun anEditedFirstAlarmIsNeverOverwrittenByTheSuggestion() {
        var distance by mutableStateOf<Double?>(null)
        show { ArmTripSheet("Dropped pin", armContext(distance), initialMode = TravelMode.RAIL, onModeChange = {}, onStart = { _, _, _, _ -> }, onFix = {}, onCancel = {}) }
        rule.onNodeWithContentDescription("Type a distance for alarm 1").performScrollTo().performClick()
        rule.onNodeWithText("Distance in km").performTextClearance()
        rule.onNodeWithText("Distance in km").performTextInput("3")
        rule.onNodeWithText("Done").performClick()
        rule.onNodeWithText("3 km").assertExists()
        distance = 80_000.0
        rule.waitForIdle()
        rule.onNodeWithText("3 km").assertExists()
    }
}
