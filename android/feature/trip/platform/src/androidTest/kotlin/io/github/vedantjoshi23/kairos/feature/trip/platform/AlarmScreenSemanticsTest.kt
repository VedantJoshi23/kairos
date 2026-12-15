package io.github.vedantjoshi23.kairos.feature.trip.platform

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.vedantjoshi23.kairos.core.designsystem.KairosTheme
import io.github.vedantjoshi23.kairos.core.designsystem.ThemeMode
import io.github.vedantjoshi23.kairos.core.kernel.AlarmId
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlertKind
import io.github.vedantjoshi23.kairos.feature.trip.domain.ChecklistItem
import io.github.vedantjoshi23.kairos.feature.trip.domain.ItemId
import io.github.vedantjoshi23.kairos.feature.trip.domain.RingingCard
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopId
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The errand alarm screen (FEAT-ERRAND-TRIP §3; UX-BRIEF §3.7; Law 14; slice E4) through
 * Compose semantics: one card per ringing alarm, newest first, each with its own Dismiss and
 * Snooze; checklist items as TalkBack checkboxes ("x, not got") that tick; Dismiss (64 dp) and
 * Snooze (72 dp) pinned and first in focus order, at 2x font with a 30-item list; the
 * lock-screen privacy rule; and the R25 labels before unlock. The real screen over the
 * keyguard with the real trip service is ErrandAlarmScreenTest in the app module.
 */
@RunWith(AndroidJUnit4::class)
class AlarmScreenSemanticsTest {
    @get:Rule val rule = createComposeRule()

    private val dismissed = mutableListOf<String?>()
    private val snoozed = mutableListOf<String?>()
    private val ticks = mutableListOf<Triple<String, String, Boolean>>()

    private val actions = AlarmActions(
        onDismiss = { dismissed += it },
        onSnooze = { snoozed += it },
        onTick = { card, item, checked -> ticks += Triple(card.stopId.value, item.id.value, checked) },
        onAck = {},
        onResume = {},
        onEndTrip = {},
    )

    private fun card(stop: String, vararg items: String, note: String? = null) = RingingCard(
        alarmId = AlarmId("$stop-alarm"),
        stopId = StopId(stop),
        stopName = stop,
        alarmName = "300 m alarm",
        description = "By the $stop door",
        radiusM = 300.0,
        note = note,
        items = items.mapIndexed { i, t -> ChecklistItem(ItemId("$stop-$i"), t) },
    )

    private val arrival = AlarmShown(AlertKind.ARRIVAL, "B-alarm", null, null, null, null)

    // From API 35 the host's safe-drawing insets shrink the viewport on the emulator, and the clock
    // and ring above the title can push it below the fold (DIV-023). The content scrolls, so
    // each line is scrolled to before it is asserted visible; the pinned actions never scroll.
    private fun show(
        cards: List<RingingCard>,
        shown: AlarmShown = arrival,
        fontScale: Float = 1f,
        showOnLockScreen: Boolean = true,
        locked: Boolean = false,
    ) = rule.setContent {
        Scaled(fontScale) {
            AlarmScreen(
                shown = shown,
                cards = cards,
                legacyDetail = legacyDetail(shown, null),
                showDetailsOnLockScreen = showOnLockScreen,
                locked = locked,
                unlocked = !locked,
                tapGuardOff = true,
                soundFailed = false,
                actions = actions,
            )
        }
    }

    @Composable
    private fun Scaled(fontScale: Float, content: @Composable () -> Unit) {
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale)) {
            KairosTheme(mode = ThemeMode.DARK) { content() }
        }
    }

    private fun checkbox(label: String) = rule.onNode(hasContentDescription(label) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox))

    @Test
    fun twoStopsRingingShowTwoCardsNewestFirstEachWithItsOwnButtons() {
        // B rang last, so it is first, and its buttons are the pinned ones.
        show(listOf(card("B", "z"), card("A", "x", "y")))
        rule.onNodeWithText("2 alarms ringing").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag(AlarmTags.HEADLINE).assert(
            SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("2 alarms ringing. Arriving at B. 1 item: z")),
        )
        val pinnedDismiss = rule.onNode(hasContentDescription("Dismiss arrival alarm at B") and hasAncestorTag(AlarmTags.ACTIONS))
        pinnedDismiss.assertIsDisplayed().assertHeightIsAtLeast(64.dp)
        rule.onNode(hasContentDescription("Snooze arrival alarm at B for 2 minutes") and hasAncestorTag(AlarmTags.ACTIONS))
            .assertHeightIsAtLeast(72.dp)
        // A's own Dismiss and Snooze sit on its card, above its checklist.
        rule.onNodeWithContentDescription("Dismiss arrival alarm at A").performScrollTo().assertHeightIsAtLeast(64.dp)
        rule.onNodeWithContentDescription("Snooze arrival alarm at A for 2 minutes").performScrollTo().assertHeightIsAtLeast(72.dp)
        rule.onAllNodesWithText("300 m alarm").assertCountEquals(2)
        rule.onNodeWithText("Within 300 m of A").assertExists()
        rule.onNodeWithText("Within 300 m of B").assertExists()

        pinnedDismiss.performClick()
        rule.onNodeWithContentDescription("Snooze arrival alarm at A for 2 minutes").performScrollTo().performClick()
        assertEquals(listOf<String?>("B-alarm"), dismissed)
        assertEquals(listOf<String?>("A-alarm"), snoozed)
    }

    /** QA: Snooze was below the fold on a short screen. On a landscape-short window both stay pinned and in view. */
    @Test
    fun onAShortLandscapeWindowDismissAndSnoozeStayInView() {
        val shown = AlarmShown(AlertKind.ARRIVAL, "A-alarm", null, null, null, null)
        rule.setContent {
            Scaled(1.3f) {
                Box(Modifier.size(width = 320.dp, height = 300.dp)) {
                    AlarmScreen(
                        shown = shown,
                        cards = listOf(card("A", "x", "y", "z", note = "Ask at the counter")),
                        legacyDetail = legacyDetail(shown, null),
                        showDetailsOnLockScreen = true,
                        locked = false,
                        unlocked = true,
                        tapGuardOff = true,
                        soundFailed = false,
                        actions = actions,
                    )
                }
            }
        }
        rule.onNode(hasContentDescription("Dismiss arrival alarm") and hasAncestorTag(AlarmTags.ACTIONS)).assertIsDisplayed().assertHeightIsAtLeast(64.dp)
        rule.onNode(hasContentDescription("Snooze arrival alarm for 2 minutes") and hasAncestorTag(AlarmTags.ACTIONS)).assertIsDisplayed().assertHeightIsAtLeast(72.dp)
    }

    @Test
    fun checklistItemsAreCheckboxesThatTick() {
        show(listOf(card("A", "x", "y")))
        // One ringing alarm keeps the slice-1 layout: its title, then its checklist.
        rule.onNodeWithText("300 m alarm · A").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag(AlarmTags.HEADLINE).assert(
            SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("300 m alarm · A. Arriving at A. 2 items: x, y")),
        )
        checkbox("x, not got").performScrollTo().assertIsOff().assertHeightIsAtLeast(48.dp).performClick()
        checkbox("y, not got").performScrollTo().assertIsOff().assertHeightIsAtLeast(48.dp)
        assertEquals(listOf(Triple("A", "A-0", true)), ticks)
        rule.onNodeWithContentDescription("Dismiss arrival alarm").assertHeightIsAtLeast(64.dp)
    }

    @Test
    fun aTickedItemReadsGotAndEverythingTickedIsSaid() {
        val done = card("A", "x").let { it.copy(items = it.items.map { i -> i.copy(checked = true) }) }
        show(listOf(done))
        checkbox("x, got").performScrollTo().assertIsOn().performClick()
        assertEquals(listOf(Triple("A", "A-0", false)), ticks)
        rule.onNodeWithText("Everything here is ticked.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun law14AtTwiceTheFontDismissAndSnoozeStayPinnedOverALongList() {
        val long = "Oat milk, the unsweetened one in the blue carton on the bottom shelf near the back"
        val items = (1..29).map { "Item $it" } + long
        show(listOf(card("A", *items.toTypedArray(), note = "Ask at the counter")), fontScale = 2f)
        val dismiss = rule.onNodeWithContentDescription("Dismiss arrival alarm")
        val snooze = rule.onNodeWithContentDescription("Snooze arrival alarm for 2 minutes")
        dismiss.assertIsDisplayed().assertHeightIsAtLeast(64.dp)
        snooze.assertIsDisplayed().assertHeightIsAtLeast(72.dp)
        // Scroll to the end of the list: the buttons never scroll away.
        checkbox("$long, not got").performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        rule.onNodeWithText(long).assertIsDisplayed()
        dismiss.assertIsDisplayed()
        snooze.assertIsDisplayed()
        rule.onAllNodesWithContentDescription("Item 1, not got").assertCountEquals(1)
        for (i in 1..29) checkbox("Item $i, not got").assertHeightIsAtLeast(48.dp)
        // Back at the first item, the buttons are still there.
        checkbox("Item 1, not got").performScrollTo().assertIsDisplayed()
        dismiss.assertIsDisplayed()
        // The action area comes before the list in TalkBack's focus order.
        rule.onNodeWithTag(AlarmTags.ACTIONS).assert(SemanticsMatcher.expectValue(SemanticsProperties.TraversalIndex, -1f))
        rule.onNodeWithTag(AlarmTags.CONTENT).assert(SemanticsMatcher.expectValue(SemanticsProperties.TraversalIndex, 0f))
    }

    @Test
    fun withDetailsHiddenTheLockedScreenShowsTheStopAndAlarmOnly() {
        show(listOf(card("A", "x", "y", note = "Back door")), showOnLockScreen = false, locked = true)
        rule.onNodeWithText("300 m alarm · A").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Within 300 m of A").assertExists()
        rule.onNodeWithText("Unlock to see 2 items").assertExists()
        rule.onAllNodesWithContentDescription("x, not got").assertCountEquals(0)
        rule.onAllNodesWithText("Back door").assertCountEquals(0)
        rule.onAllNodesWithText("By the A door").assertCountEquals(0)
        rule.onNodeWithTag(AlarmTags.HEADLINE).assert(
            SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("300 m alarm · A. Arriving at A.")),
        )
        // Dismiss and Snooze work either way.
        rule.onNodeWithContentDescription("Dismiss arrival alarm").assertHeightIsAtLeast(64.dp).performClick()
        assertEquals(listOf<String?>("A-alarm"), dismissed)
    }

    @Test
    fun withDetailsOnTheLockedScreenShowsTheChecklist() {
        show(listOf(card("A", "x")), showOnLockScreen = true, locked = true)
        checkbox("x, not got").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(1, ticks.size)
    }

    @Test
    fun theInterruptedAlertBeforeUnlockListsTheStopLabels() {
        val shown = AlarmShown(AlertKind.TRIP_INTERRUPTED, null, null, null, null, "2 stops still armed: Grocer A, Pharmacy")
        show(emptyList(), shown = shown, locked = true)
        // The content scrolls above the pinned actions. From API 35 the host's safe-drawing insets
        // shrink the viewport on the emulator, so scroll to each line instead of assuming it is in view.
        rule.onNodeWithText("Trip alarm interrupted").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("2 stops still armed: Grocer A, Pharmacy", substring = true).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Unlock to resume").assertHeightIsAtLeast(72.dp)
    }

    @Test
    fun withNoTripTheArrivalScreenIsTheSliceOneScreen() {
        val shown = AlarmShown(AlertKind.ARRIVAL, null, 10_000.0, 9_600.0, null, null)
        show(emptyList(), shown = shown)
        rule.onNodeWithText("You're nearly there").performScrollTo().assertIsDisplayed()
        rule.onNodeWithContentDescription("Dismiss arrival alarm").assertHeightIsAtLeast(64.dp).performClick()
        assertEquals(listOf<String?>(null), dismissed)
    }

    private fun hasAncestorTag(tag: String) = hasAnyAncestor(hasTestTag(tag))
}
