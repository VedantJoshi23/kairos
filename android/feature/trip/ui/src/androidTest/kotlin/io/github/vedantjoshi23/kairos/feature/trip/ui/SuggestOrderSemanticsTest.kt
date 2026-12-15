package io.github.vedantjoshi23.kairos.feature.trip.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.vedantjoshi23.kairos.core.designsystem.KairosTheme
import io.github.vedantjoshi23.kairos.feature.trip.domain.PlanRules
import io.github.vedantjoshi23.kairos.feature.trip.domain.PreflightInput
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopPrompt
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopState
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * "Suggest order" and the path panel (slice E5; FEAT-ERRAND-TRIP §3 "Order and line"; Law 14):
 * the button is labelled, ≥48 dp at 1x and 2x font, offered with 2 or more stops to order (with
 * the reason otherwise), and its tap is what reorders; the suggestion's label shows while the
 * order holds; each straight leg and the total are announced, with no ETA. The order itself
 * comes from BC7 through app/ (ErrandPathTest); here the callback applies a fixed one.
 */
@RunWith(AndroidJUnit4::class)
class SuggestOrderSemanticsTest {
    @get:Rule val rule = createComposeRule()

    private val label = "Straight-line order (offline)"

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

    private fun draft(name: String, lat: Double) = StopDraft(id = name, lat = lat, lon = 72.87, name = name)

    /** A plan of [names] whose "Suggest order" applies [suggested] (indexes), as app/ does. */
    @Composable
    private fun Plan(names: List<String>, suggested: List<Int>, taps: MutableList<Unit> = mutableListOf()) {
        val list = remember { mutableStateListOf<StopDraft>().apply { names.forEachIndexed { i, n -> add(draft(n, 19.0 + i / 100.0)) } } }
        var applied by remember { mutableStateOf<List<String>?>(null) }
        val ids = list.map { it.id }
        PlanSheet(
            stops = list,
            context = PlanContext(distanceToM = { _, _ -> null }, preflight = { ready.copy(smallestRadiusM = it) }),
            initialMode = TravelMode.WALK,
            onModeChange = {},
            onEdit = {},
            onMove = { from, to ->
                val moved = PlanRules.moved(list.toList(), from, to)
                list.clear()
                list.addAll(moved)
            },
            onRemove = { list.removeAt(it) },
            onAddStop = {},
            onStart = { _, _ -> },
            onFix = {},
            onBack = {},
            path = PathView(
                "Straight line (offline)",
                (listOf("You") + ids).zipWithNext { a, b -> PathLegView(a, b, 1_500.0) },
            ),
            orderLabel = label.takeIf { applied == ids },
            onSuggestOrder = {
                taps += Unit
                val now = list.toList()
                list.clear()
                list.addAll(suggested.map { now[it] })
                applied = list.map { it.id }
            },
        )
    }

    @Test
    fun suggestOrderReordersThePlanOnlyWhenTappedAndShowsItsLabel() {
        val taps = mutableListOf<Unit>()
        // A, B, C planned out of order; the suggestion is B, C, A.
        show { Plan(listOf("A", "B", "C"), suggested = listOf(1, 2, 0), taps = taps) }
        rule.onNodeWithText(label).assertDoesNotExist()
        rule.onNodeWithText("Suggest order").performScrollTo().assertIsEnabled().assertHasClickAction().assertHeightIsAtLeast(48.dp).performClick()
        rule.waitForIdle()
        assertEquals(1, taps.size)
        // B is first (no Move up), A is last (no Move down).
        rule.onAllNodesWithContentDescription("Move B up").assertCountEquals(0)
        rule.onAllNodesWithContentDescription("Move A down").assertCountEquals(0)
        rule.onNodeWithText(label).performScrollTo()
        // A move by the user is their order: the label goes.
        rule.onNodeWithContentDescription("Move A up").performScrollTo().performClick()
        rule.onNodeWithText(label).assertDoesNotExist()
    }

    @Test
    fun legsAndTotalAreAnnouncedStraightLineWithNoEta() {
        show { Plan(listOf("A", "B", "C"), suggested = listOf(0, 1, 2)) }
        rule.onNodeWithContentDescription("Straight line (offline), 4.5 km in total").performScrollTo()
        listOf("From You to A, 1.5 km", "From A to B, 1.5 km", "From B to C, 1.5 km").forEach {
            rule.onNodeWithContentDescription(it).performScrollTo()
        }
    }

    @Test
    fun oneStopOffersNoSuggestionAndSaysWhy() {
        show { Plan(listOf("A"), suggested = listOf(0)) }
        rule.onNodeWithText("Suggest order").performScrollTo().assertIsNotEnabled()
        rule.onNodeWithText("Add a second stop to get a suggested order.").performScrollTo()
    }

    @Test
    fun suggestOrderKeeps48dpAtDoubleFont() {
        show(fontScale = 2f) { Plan(listOf("A", "B"), suggested = listOf(1, 0)) }
        rule.onNodeWithText("Suggest order").performScrollTo().assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun theTripStopListOffersSuggestOrderWhileTwoStopsAreLeft() {
        val taps = mutableListOf<Unit>()
        var stops by mutableStateOf(listOf(view("A", StopState.DONE), view("B", StopState.PENDING), view("C", StopState.ARRIVED)))
        show {
            TripStopsSheet(
                stops = stops,
                onTick = { _, _, _ -> },
                onMove = { _, _ -> },
                onEdit = {},
                onDone = {},
                onRemove = {},
                onBack = {},
                path = null,
                orderLabel = null,
                onSuggestOrder = { taps += Unit },
            )
        }
        // A done stop keeps its number and reads as done (DIV-010 ruling); the others keep "Stop N".
        rule.onNodeWithContentDescription("Stop 1, A, done").performScrollTo()
        rule.onNodeWithContentDescription("Stop 2").performScrollTo()
        rule.onNodeWithText("Suggest order").performScrollTo().assertIsEnabled().assertHeightIsAtLeast(48.dp).performClick()
        rule.waitForIdle()
        assertEquals(1, taps.size)
        stops = stops.map { if (it.id == "B") it.copy(state = StopState.DONE) else it }
        rule.onNodeWithContentDescription("Stop 2, B, done").performScrollTo()
        rule.onNodeWithText("Suggest order").performScrollTo().assertIsNotEnabled()
    }

    private fun view(id: String, state: StopState) =
        TripStopView(id, id, state, null, emptyList(), null, listOf(500.0), StopPrompt.NONE, isNext = false)
}
