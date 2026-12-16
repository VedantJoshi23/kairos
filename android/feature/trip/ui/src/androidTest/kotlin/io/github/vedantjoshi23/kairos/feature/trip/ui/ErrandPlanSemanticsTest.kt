package io.github.vedantjoshi23.kairos.feature.trip.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertTouchWidthIsEqualTo
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.vedantjoshi23.kairos.core.designsystem.KairosTheme
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmTriggerMode
import io.github.vedantjoshi23.kairos.feature.trip.domain.ArrivalPolicy
import io.github.vedantjoshi23.kairos.feature.trip.domain.ChecklistItem
import io.github.vedantjoshi23.kairos.feature.trip.domain.DistanceFormat
import io.github.vedantjoshi23.kairos.feature.trip.domain.ItemId
import io.github.vedantjoshi23.kairos.feature.trip.domain.PlanRules
import io.github.vedantjoshi23.kairos.feature.trip.domain.PreflightInput
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopPlan
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopPrompt
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopState
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * FEAT-ERRAND-TRIP §3 (slice E3; Law 14): the plan flow, the stop editor, the checklist
 * editor, the caps (10 stops, 3 alarms, 30 items; DIV-008), the R4 dialog per stop, and the
 * stop list during a trip with its confirmations, through Compose semantics: every control
 * is labelled and ≥48 dp, at 1x and 2x font.
 */
@RunWith(AndroidJUnit4::class)
class ErrandPlanSemanticsTest {
    @get:Rule val rule = createComposeRule()

    private fun show(fontScale: Float = 1f, content: @Composable () -> Unit) = rule.setContent {
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale)) {
            KairosTheme { content() }
        }
    }

    private val ready = PreflightInput(
        disclosureRecorded = true, locationPermissionGranted = true, systemLocationOn = true,
        fixSourceAvailable = true, preciseGranted = true, reportedAccuracyM = null,
        notificationsGranted = true, alarmVolume = 16, alarmVolumeMax = 16, fullScreenIntentAvailable = true,
        smallestRadiusM = 500.0,
    )

    /** [distances] by stop name; a stop not listed has no known distance. */
    private fun context(distances: Map<Double, Double> = emptyMap()) = PlanContext(
        distanceToM = { lat, _ -> distances[lat] },
        preflight = { smallest -> ready.copy(smallestRadiusM = smallest) },
    )

    private fun draft(name: String, lat: Double, vararg items: String) = StopDraft(
        id = name,
        lat = lat,
        lon = 72.87,
        name = name,
        items = items.map { ItemDraft("$name-$it", it) },
    )

    /** The owner's worked example (KC-188): x, y at A; z at B; w, g at C. */
    private fun abc() = listOf(draft("A", 19.01, "x", "y"), draft("B", 19.02, "z"), draft("C", 19.03, "w", "g"))

    @Composable
    private fun Plan(
        stops: MutableList<StopDraft>,
        context: PlanContext = context(),
        mode: TravelMode? = TravelMode.WALK,
        started: MutableList<Pair<TravelMode, List<StopPlan>>> = mutableListOf(),
    ) {
        val list = remember { mutableStateListOf<StopDraft>().apply { addAll(stops) } }
        PlanSheet(
            stops = list,
            context = context,
            initialMode = mode,
            onModeChange = {},
            onEdit = {},
            onMove = { from, to ->
                val moved = PlanRules.moved(list.toList(), from, to)
                list.clear()
                list.addAll(moved)
            },
            onRemove = { list.removeAt(it) },
            onAddStop = {},
            onStart = { m, plans -> started += m to plans },
            onFix = {},
            onBack = {},
        )
    }

    // ---- The plan flow ----

    @Test
    fun planListsStopsInOrderAndStartsThemWithTheirItems() {
        val started = mutableListOf<Pair<TravelMode, List<StopPlan>>>()
        show { Plan(abc().toMutableList(), started = started) }
        listOf("A", "B", "C").forEachIndexed { i, n ->
            rule.onNodeWithContentDescription("Stop ${i + 1}", useUnmergedTree = true).assertExists()
            rule.onNodeWithText(n).assertExists()
        }
        rule.onAllNodesWithText("1 alarm · 2 items").assertCountEquals(2) // A and C
        rule.onNodeWithText("1 alarm · 1 item").assertExists() // B
        rule.onNodeWithContentDescription("Start trip with 3 stops").assertIsEnabled().performClick()
        rule.waitForIdle()
        val (mode, plans) = started.single()
        assertEquals(TravelMode.WALK, mode)
        assertEquals(listOf("A", "B", "C"), plans.map { it.name })
        assertEquals(listOf(listOf("x", "y"), listOf("z"), listOf("w", "g")), plans.map { p -> p.items.map { it.text } })
        assertTrue("no stop was inside its radius, so every alarm is a radius alarm", plans.flatMap { it.alarms }.all { it.triggerMode == AlarmTriggerMode.RADIUS })
    }

    @Test
    fun moveUpAndDownReorderAndAreLabelledAt48dp() {
        val started = mutableListOf<Pair<TravelMode, List<StopPlan>>>()
        show { Plan(abc().toMutableList(), started = started) }
        rule.onAllNodesWithContentDescription("Move A up").assertCountEquals(0) // the first stop can't move up
        rule.onAllNodesWithContentDescription("Move C down").assertCountEquals(0)
        rule.onNodeWithContentDescription("Move C up").performScrollTo().assertTouchHeightIsEqualTo(48.dp).assertTouchWidthIsEqualTo(48.dp).performClick()
        rule.onNodeWithContentDescription("Move A down").performScrollTo().performClick()
        rule.onNodeWithContentDescription("Start trip with 3 stops").performClick()
        rule.waitForIdle()
        assertEquals(listOf("C", "A", "B"), started.single().second.map { it.name })
        listOf("Edit B", "Remove B").forEach { rule.onNodeWithContentDescription(it).performScrollTo().assertTouchHeightIsEqualTo(48.dp) }
    }

    @Test
    fun removeDropsAStopWithoutAsking() {
        show { Plan(abc().toMutableList()) }
        rule.onNodeWithContentDescription("Remove B").performScrollTo().performClick()
        rule.onAllNodesWithText("B").assertCountEquals(0)
        rule.onNodeWithContentDescription("Start trip with 2 stops").assertExists()
    }

    @Test
    fun noModeChosenMeansNoStart() {
        show { Plan(abc().toMutableList(), mode = null) }
        rule.onNodeWithContentDescription("Start trip with 3 stops").assertIsNotEnabled()
    }

    /** FEAT-ERRAND-TRIP §7: there are 10 stops, so "Add a stop" is disabled with the reason. */
    @Test
    fun tenStopsDisableAddAStop() {
        show { Plan((1..10).map { draft("S$it", 19.0 + it / 100.0) }.toMutableList()) }
        rule.onNodeWithText("Add a stop").performScrollTo().assertIsNotEnabled()
        rule.onNodeWithText("Up to 10 stops per trip").assertExists()
    }

    @Test
    fun nineStopsStillAllowAddAStop() {
        show { Plan((1..9).map { draft("S$it", 19.0 + it / 100.0) }.toMutableList()) }
        rule.onNodeWithText("Add a stop").performScrollTo().assertIsEnabled().assertHeightIsAtLeast(48.dp)
        rule.onAllNodesWithText("Up to 10 stops per trip").assertCountEquals(0)
    }

    /** R4 per stop (DIV-009): already inside B's radius, "Arm anyway" arms B's alarm PENDING_ARRIVAL and nothing else. */
    @Test
    fun theR4DialogAsksPerStopAndArmAnywayIsPendingArrival() {
        val started = mutableListOf<Pair<TravelMode, List<StopPlan>>>()
        show { Plan(abc().toMutableList(), context = context(mapOf(19.01 to 3_000.0, 19.02 to 200.0, 19.03 to 5_000.0)), started = started) }
        rule.onNodeWithContentDescription("Start trip with 3 stops").performClick()
        rule.onNodeWithText("You're already within 500 m of B").assertExists()
        rule.onNodeWithText("It will then ring when you're about 100 m away.", substring = true).assertExists()
        assertTrue(started.isEmpty())
        rule.onNodeWithText("Arm anyway").performClick()
        rule.waitForIdle()
        val plans = started.single().second
        assertEquals(listOf(AlarmTriggerMode.RADIUS), plans[0].alarms.map { it.triggerMode })
        assertEquals(listOf(AlarmTriggerMode.PENDING_ARRIVAL), plans[1].alarms.map { it.triggerMode })
        assertEquals(listOf(AlarmTriggerMode.RADIUS), plans[2].alarms.map { it.triggerMode })
    }

    /** One dialog for every stop already inside (DIV-028), one decision. */
    @Test
    fun severalStopsInsideAskOnceAndArmAnywayCoversAll() {
        val started = mutableListOf<Pair<TravelMode, List<StopPlan>>>()
        show { Plan(abc().toMutableList(), context = context(mapOf(19.01 to 200.0, 19.02 to 300.0, 19.03 to 5_000.0)), started = started) }
        rule.onNodeWithContentDescription("Start trip with 3 stops").performClick()
        rule.onNodeWithText("You're already within range of 2 stops").assertExists()
        rule.onAllNodesWithText("Arm anyway").assertCountEquals(1)
        rule.onNodeWithText("Arm anyway").performClick()
        rule.waitForIdle()
        val plans = started.single().second
        assertEquals(listOf(AlarmTriggerMode.PENDING_ARRIVAL), plans[0].alarms.map { it.triggerMode })
        assertEquals(listOf(AlarmTriggerMode.PENDING_ARRIVAL), plans[1].alarms.map { it.triggerMode })
        assertEquals(listOf(AlarmTriggerMode.RADIUS), plans[2].alarms.map { it.triggerMode })
    }

    /** DIV-028 R3: one line per stop, each with its own arrival distance; the shared value is gone. */
    @Test
    fun severalStopsInsideListEachWithItsOwnRingingDistance() {
        val wide = ArrivalPolicy.forRadii(TravelMode.DRIVE, listOf(5_000.0))
        val narrow = ArrivalPolicy.forRadii(TravelMode.DRIVE, listOf(300.0))
        assertTrue("the two stops must ring at different distances for this test", wide != narrow)
        val stops = listOf(
            draft("A", 19.01).copy(alarms = listOf(AlarmDraft(0, 5_000.0))),
            draft("B", 19.02).copy(alarms = listOf(AlarmDraft(0, 300.0))),
        )
        show { Plan(stops.toMutableList(), context = context(mapOf(19.01 to 100.0, 19.02 to 100.0)), mode = TravelMode.DRIVE) }
        rule.onNodeWithContentDescription("Start trip with 2 stops").performClick()
        rule.onNodeWithText("Stop 1 \u00b7 A: within ${DistanceFormat.radius(5_000.0)}, rings at about ${DistanceFormat.radius(wide)}", substring = true).assertExists()
        rule.onNodeWithText("Stop 2 \u00b7 B: within ${DistanceFormat.radius(300.0)}, rings at about ${DistanceFormat.radius(narrow)}", substring = true).assertExists()
        rule.onNodeWithText("Each stop will then ring at the distance shown.", substring = true).assertExists()
        rule.onAllNodesWithText("It will then ring when you're about", substring = true).assertCountEquals(0)
    }

    @Test
    fun changeDistanceArmsNothing() {
        val started = mutableListOf<Pair<TravelMode, List<StopPlan>>>()
        show { Plan(abc().toMutableList(), context = context(mapOf(19.02 to 200.0)), started = started) }
        rule.onNodeWithContentDescription("Start trip with 3 stops").performClick()
        rule.onNodeWithText("Change distance").performClick()
        rule.waitForIdle()
        assertTrue(started.isEmpty())
        rule.onAllNodesWithText("Arm anyway").assertCountEquals(0)
    }

    @Test
    fun planAtDoubleFontKeepsEveryControlAt48dp() {
        show(fontScale = 2f) { Plan(abc().toMutableList()) }
        listOf("Move B up", "Move B down", "Edit B", "Remove B").forEach {
            rule.onNodeWithContentDescription(it).performScrollTo().assertTouchHeightIsEqualTo(48.dp)
        }
        rule.onNodeWithText("Add a stop").performScrollTo().assertHeightIsAtLeast(48.dp)
        rule.onNodeWithContentDescription("Start trip with 3 stops").assertHeightIsAtLeast(56.dp)
    }

    // ---- The stop editor and the checklist editor ----

    @Test
    fun stopEditorSavesNameNoteItemsAndDropsBlankItems() {
        var saved: StopDraft? = null
        show { StopEditor(1, StopDraft.at(19.0, 72.8), context(), "Save stop", onSave = { saved = it }, onCancel = {}) }
        rule.onNode(hasSetTextAction() and hasText("Stop name")).performTextInput("Grocer A")
        rule.onNode(hasSetTextAction() and hasText("Note (optional)")).performTextInput("Ask for the ripe ones")
        rule.onNodeWithText("Add item").performScrollTo().performClick()
        rule.onNode(hasSetTextAction() and hasText("Item 1")).performTextInput("x")
        rule.onNodeWithText("Add item").performScrollTo().performClick()
        rule.onNodeWithText("Add item").performScrollTo().performClick()
        rule.onNode(hasSetTextAction() and hasText("Item 2")).performTextInput("y")
        rule.onNodeWithContentDescription("Remove item 3").performScrollTo().assertTouchHeightIsEqualTo(48.dp)
        rule.onNodeWithContentDescription("Save stop: Grocer A").performClick()
        rule.waitForIdle()
        val s = requireNotNull(saved)
        assertEquals("Grocer A", s.name)
        assertEquals("Ask for the ripe ones", s.note)
        assertEquals(listOf("x", "y"), s.items.map { it.text })
        assertEquals(1, s.alarms.size)
    }

    @Test
    fun aBlankNameIsAnnouncedAsStopN() {
        show { StopEditor(3, StopDraft.at(19.0, 72.8), context(), "Save stop", onSave = {}, onCancel = {}) }
        rule.onNodeWithContentDescription("Save stop: Stop 3").assertIsEnabled()
        rule.onNodeWithContentDescription("Back without saving").assertTouchHeightIsEqualTo(48.dp)
    }

    /** FEAT-ERRAND-TRIP §3: 0-30 items; the 31st can't be added and the reason shows. */
    @Test
    fun checklistCapsAtThirtyItems() {
        var items = (1..29).map { ItemDraft("i$it", "item $it") }
        show {
            val list = remember { mutableStateListOf<ItemDraft>().apply { addAll(items) } }
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ChecklistEditor(list) {
                    list.clear()
                    list.addAll(it)
                    items = it
                }
            }
        }
        rule.onNodeWithText("Add item").performScrollTo().assertIsEnabled().performClick()
        rule.waitForIdle()
        assertEquals(30, items.size)
        rule.onNodeWithText("Add item").performScrollTo().assertIsNotEnabled()
        rule.onNodeWithText("Up to 30 items per stop").assertExists()
    }

    /** DIV-008: the stop editor caps a stop at three alarms, and keeps at least one. */
    @Test
    fun stopEditorCapsAlarmsAtThree() {
        show { StopEditor(1, StopDraft.at(19.0, 72.8), context(), "Save stop", onSave = {}, onCancel = {}) }
        rule.onAllNodesWithContentDescription("Remove alarm 1").assertCountEquals(0)
        rule.onNodeWithText("Add another alarm").performScrollTo().performClick()
        rule.onNodeWithText("Add another alarm").performScrollTo().performClick()
        rule.onNodeWithText("Add another alarm").performScrollTo().assertIsNotEnabled()
        rule.onNodeWithText("Up to 3 alarms per stop").assertExists()
        rule.onNodeWithContentDescription("Remove alarm 3").performScrollTo().performClick()
        rule.onNodeWithText("Add another alarm").performScrollTo().assertIsEnabled()
        // The E1 controls: name, sound and vibration per alarm.
        rule.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button) and hasClickLabel("Edit name, sound and vibration for alarm 1")).assertCountEquals(1)
    }

    /** DIV-008 on the one-stop path: the arm form can no longer go past three alarms. */
    @Test
    fun armFormCapsAlarmsAtThree() {
        show {
            ArmTripSheet(
                "Dropped pin",
                ArmContext(tripDistanceM = null, preflight = { ready.copy(smallestRadiusM = it) }),
                initialMode = TravelMode.RAIL,
                onModeChange = {},
                onStart = { _, _, _, _ -> },
                onFix = {},
                onCancel = {},
            )
        }
        rule.onNodeWithText("Add another alarm").performScrollTo().performClick()
        rule.onNodeWithText("Add another alarm").performScrollTo().performClick()
        rule.onNodeWithText("Add another alarm").performScrollTo().assertIsNotEnabled()
        rule.onNodeWithText("Up to 3 alarms per stop").assertExists()
        rule.onNodeWithContentDescription("Start trip with alarms at 2 km, 1 km and 500 m").assertExists()
    }

    @Test
    fun stopEditorAtDoubleFontKeepsControlsAt48dp() {
        show(fontScale = 2f) {
            StopEditor(2, draft("B", 19.02, "z"), context(), "Save stop", onSave = {}, onCancel = {})
        }
        rule.onNodeWithContentDescription("Remove item 1").performScrollTo().assertTouchHeightIsEqualTo(48.dp)
        rule.onNodeWithText("Add item").performScrollTo().assertHeightIsAtLeast(48.dp)
        rule.onNodeWithText("Add another alarm").performScrollTo().assertHeightIsAtLeast(48.dp)
        rule.onNodeWithContentDescription("Type a distance for alarm 1").performScrollTo().assertTouchHeightIsEqualTo(48.dp)
        rule.onNodeWithContentDescription("Save stop: B").assertHeightIsAtLeast(56.dp)
    }

    // ---- During a trip ----

    private fun view(id: String, name: String, prompt: StopPrompt, vararg items: Pair<String, Boolean>, next: Boolean = false) = TripStopView(
        id = id,
        name = name,
        state = StopState.PENDING,
        note = null,
        items = items.map { (t, c) -> ChecklistItem(ItemId("$id-$t"), t, c) },
        distanceM = 1_200.0,
        armedRadiiM = listOf(500.0),
        prompt = prompt,
        isNext = next,
    )

    @Test
    fun tripCardShowsNextStopStatesAndTicks() {
        var opened = false
        show {
            ErrandTripSummary(
                listOf(view("a", "Grocer A", StopPrompt.CONFIRM, "x" to true, "y" to false, next = true), view("b", "Pharmacy", StopPrompt.CONFIRM, "z" to false)),
            ) { opened = true }
        }
        rule.onNodeWithText("Errand · 2 stops").assertExists()
        rule.onNodeWithText("Next stop: Grocer A").assertExists()
        rule.onNodeWithText("1.2 km in a straight line").assertExists()
        rule.onNodeWithText("1. Grocer A · Not yet · 1 of 2 items").assertExists()
        rule.onNodeWithText("2. Pharmacy · Not yet · 0 of 1 item").assertExists()
        rule.onNodeWithText("Stops and checklists").assertHeightIsAtLeast(48.dp).performClick()
        assertTrue(opened)
    }

    @Test
    fun itemsAreCheckboxesLabelledGotOrNotGot() {
        val ticks = mutableListOf<Triple<String, String, Boolean>>()
        show { TripStopsSheet(listOf(view("a", "Grocer A", StopPrompt.CONFIRM, "x" to false, "y" to true)), onTick = { s, i, c -> ticks += Triple(s, i, c) }, onMove = { _, _ -> }, onEdit = {}, onDone = {}, onRemove = {}, onBack = {}) }
        val x = rule.onNode(hasContentDescription("x, not got") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox))
        x.assertIsOff().assertHeightIsAtLeast(48.dp).performClick()
        rule.onNode(hasContentDescription("y, got")).assertIsOn()
        assertEquals(listOf(Triple("a", "a-x", true)), ticks)
    }

    @Test
    fun removingAStopWithAnActiveAlarmAsksFirst() {
        val removed = mutableListOf<String>()
        show { TripStopsSheet(listOf(view("a", "Grocer A", StopPrompt.CONFIRM), view("b", "Pharmacy", StopPrompt.CONFIRM)), onTick = { _, _, _ -> }, onMove = { _, _ -> }, onEdit = {}, onDone = {}, onRemove = { removed += it }, onBack = {}) }
        rule.onNodeWithContentDescription("Remove Pharmacy").performScrollTo().assertTouchHeightIsEqualTo(48.dp).performClick()
        rule.onNodeWithText("Remove Pharmacy?").assertExists()
        rule.onNodeWithText("Its alarms will be turned off.").assertExists()
        rule.onNodeWithText("Keep stop").performClick()
        assertTrue(removed.isEmpty())
        rule.onNodeWithContentDescription("Remove Pharmacy").performClick()
        rule.onNodeWithText("Remove").performClick()
        rule.waitForIdle()
        assertEquals(listOf("b"), removed)
    }

    /** Removing the last stop with an active alarm is "End trip", with its dialog. */
    @Test
    fun removingTheLastArmedStopUsesTheEndTripDialog() {
        val removed = mutableListOf<String>()
        show { TripStopsSheet(listOf(view("a", "Grocer A", StopPrompt.NONE), view("b", "Pharmacy", StopPrompt.END_TRIP)), onTick = { _, _, _ -> }, onMove = { _, _ -> }, onEdit = {}, onDone = {}, onRemove = { removed += it }, onBack = {}) }
        rule.onNodeWithContentDescription("Remove Pharmacy").performScrollTo().performClick()
        rule.onNodeWithText("End this trip?").assertExists()
        rule.onNodeWithText("End trip").performClick()
        rule.waitForIdle()
        assertEquals(listOf("b"), removed)
        // A stop with no active alarm is removed without a dialog.
        rule.onNodeWithContentDescription("Remove Grocer A").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(listOf("b", "a"), removed)
    }

    @Test
    fun doneHereWithAnActiveAlarmAsksAndSaysWhenItEndsTheTrip() {
        val done = mutableListOf<String>()
        show { TripStopsSheet(listOf(view("a", "Grocer A", StopPrompt.END_TRIP, "x" to true)), onTick = { _, _, _ -> }, onMove = { _, _ -> }, onEdit = {}, onDone = { done += it }, onRemove = {}, onBack = {}) }
        rule.onNodeWithText("Everything here is ticked.").assertExists()
        rule.onNodeWithContentDescription("Done at Grocer A").assertHeightIsAtLeast(48.dp).performClick()
        rule.onNodeWithText("Done at Grocer A?").assertExists()
        rule.onNodeWithText("Its alarms will be turned off, and this ends the trip.").assertExists()
        rule.onNodeWithText("Not yet").performClick()
        assertTrue("ticking everything never applies Done here", done.isEmpty())
        rule.onNodeWithContentDescription("Done at Grocer A").performClick()
        // The dialog's button, not the card's (which is labelled "Done at Grocer A").
        rule.onNode(hasText("Done here") and !hasContentDescription("Done at Grocer A")).performClick()
        rule.waitForIdle()
        assertEquals(listOf("a"), done)
    }

    @Test
    fun tripStopMovesAreLabelled() {
        val moves = mutableListOf<Pair<Int, Int>>()
        show(fontScale = 2f) { TripStopsSheet(listOf(view("a", "Grocer A", StopPrompt.CONFIRM), view("b", "Pharmacy", StopPrompt.CONFIRM)), onTick = { _, _, _ -> }, onMove = { f, t -> moves += f to t }, onEdit = {}, onDone = {}, onRemove = {}, onBack = {}) }
        rule.onNodeWithContentDescription("Move Pharmacy up").performScrollTo().assertTouchHeightIsEqualTo(48.dp).performClick()
        rule.onNodeWithContentDescription("Edit Grocer A").performScrollTo().assertTouchHeightIsEqualTo(48.dp)
        assertEquals(listOf(1 to 0), moves)
    }

    @Test
    fun addStopHereAsksAndExplainsTheCap() {
        var added = false
        show { AddStopHereDialog(canAdd = true, onAdd = { added = true }, onDismiss = {}) }
        rule.onNodeWithText("Add stop here?").assertExists()
        rule.onNodeWithText("Add stop").performClick()
        assertTrue(added)
    }

    @Test
    fun addStopHereAtTheCapSaysWhy() {
        show { AddStopHereDialog(canAdd = false, onAdd = {}, onDismiss = {}) }
        rule.onNodeWithText("Up to 10 stops per trip").assertExists()
        rule.onAllNodesWithText("Add stop").assertCountEquals(0)
    }

    private fun hasClickLabel(label: String) = SemanticsMatcher("click label $label") { node ->
        node.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsActions.OnClick) { null }?.label == label
    }
}
