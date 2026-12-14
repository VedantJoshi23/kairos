package io.github.vedantjoshi23.kairos

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertTouchWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.vedantjoshi23.kairos.core.designsystem.KairosTheme
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.map.domain.SkinMeta
import io.github.vedantjoshi23.kairos.feature.map.ui.MapSkins
import io.github.vedantjoshi23.kairos.feature.map.ui.MapStylePill
import io.github.vedantjoshi23.kairos.feature.places.api.Place
import io.github.vedantjoshi23.kairos.feature.places.api.PlacesApi
import io.github.vedantjoshi23.kairos.feature.places.api.SearchBoost
import io.github.vedantjoshi23.kairos.feature.places.api.SearchOutcome
import io.github.vedantjoshi23.kairos.feature.places.api.SearchSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Search at the top and the map style pill (owner request 2026-12-14) through Compose semantics
 * (Law 14): the field opens focused at the top with the results below it, back closes it, and
 * the pill is a 48 dp pill that swipes and offers TalkBack next and previous.
 */
@RunWith(AndroidJUnit4::class)
class TopSearchSemanticsTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val station = Place("Ankleshwar Junction", "Ankleshwar, Gujarat", LatLng(21.6264, 73.0152), "railway", "station")

    private val places = object : PlacesApi {
        override suspend fun search(query: String, near: LatLng?, boost: SearchBoost, walkFrom: LatLng?): SearchOutcome =
            SearchOutcome(query, listOf(station), SearchSource.ONLINE, "Search by Photon · © OpenStreetMap", null)

        override suspend fun reverse(at: LatLng): Place? = null
    }

    private fun panel(onPick: (Place) -> Unit = {}) {
        rule.setContent {
            KairosTheme {
                var open by remember { mutableStateOf(true) }
                SearchOverlayHost(
                    open = open,
                    search = { PlaceSearchPanel(places, "Search stations and places", { null }, SearchBoost.RAIL, { null }, onPick, onClose = { open = false }) },
                ) {}
            }
        }
    }

    @Test fun theFieldOpensFocusedAtTheTopWithTheHintBelowIt() {
        panel()
        val field = rule.onNode(hasSetTextAction())
        field.assertIsFocused()
        val fieldBounds = field.getUnclippedBoundsInRoot()
        val hintBounds = rule.onNodeWithText(SEARCH_HINT).getUnclippedBoundsInRoot()
        assertTrue("the field sits above the hint", fieldBounds.bottom <= hintBounds.top)
        assertTrue("the field is at the top", fieldBounds.top < 120.dp)
        rule.onNodeWithContentDescription("Close search").assertHasClickAction().assertTouchHeightIsEqualTo(48.dp).assertTouchWidthIsEqualTo(48.dp)
    }

    @Test fun resultsListTopDownBelowTheFieldAndAPickReturnsThePlace() {
        var picked: Place? = null
        panel(onPick = { picked = it })
        rule.onNode(hasSetTextAction()).performTextInput("Ankle")
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Ankleshwar Junction").fetchSemanticsNodes().isNotEmpty() }
        val fieldBottom = rule.onNode(hasSetTextAction()).getUnclippedBoundsInRoot().bottom
        assertTrue(rule.onNodeWithText("Ankleshwar Junction").getUnclippedBoundsInRoot().top >= fieldBottom)
        rule.onNodeWithText("Search by Photon · © OpenStreetMap").assertExists()
        rule.onNodeWithText("Ankleshwar Junction").performClick()
        rule.runOnIdle { assertEquals(station, picked) }
    }

    @Test fun systemBackAndTheArrowCloseIt() {
        panel()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitUntil(2_000) { rule.onAllNodesWithText(SEARCH_HINT).fetchSemanticsNodes().isEmpty() }
    }

    @Test fun theArrowClosesIt() {
        panel()
        rule.onNodeWithContentDescription("Close search").performClick()
        rule.waitUntil(2_000) { rule.onAllNodesWithText(SEARCH_HINT).fetchSemanticsNodes().isEmpty() }
    }

    private val skins = listOf(SkinMeta("terrain-sepia", false, false, "#B5651D"), SkinMeta("vertical-night", false, false, "#4FC3F7"), SkinMeta("cube-3d", true, false, "#7CB342"))

    private fun pill(selected: MutableList<String>) {
        rule.setContent {
            KairosTheme {
                var id by remember { mutableStateOf("terrain-sepia") }
                val onSelect: (String) -> Unit = { next ->
                    id = next
                    selected += next
                }
                MapStylePill(MapSkins(skins = skins, selectedSkin = id, onSelectSkin = onSelect, flat = true, onFlatChange = {}, showGrid = false), onOpen = {})
            }
        }
    }

    @Test fun thePillIsWiderThanTallAndSwipesThroughTheStyles() {
        val selected = mutableListOf<String>()
        pill(selected)
        val node = rule.onNodeWithContentDescription("Map style: Terrain Sepia. Double-tap to open map styles.")
        node.assertHasClickAction().assertTouchHeightIsEqualTo(48.dp)
        val bounds = node.getUnclippedBoundsInRoot()
        assertTrue("a pill, not a circle", bounds.width >= 104.dp)
        node.performTouchInput { swipeLeft() }
        rule.runOnIdle { assertEquals(listOf("vertical-night"), selected) }
        rule.onNodeWithContentDescription("Map style: Vertical Night. Double-tap to open map styles.").performTouchInput { swipeRight() }
        rule.runOnIdle { assertEquals(listOf("vertical-night", "terrain-sepia"), selected) }
    }

    @Test fun talkBackCanStepToTheNextAndPreviousStyle() {
        val selected = mutableListOf<String>()
        pill(selected)
        val node = rule.onNodeWithContentDescription("Map style: Terrain Sepia. Double-tap to open map styles.")
        val actions = node.fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertEquals(listOf("Next map style", "Previous map style"), actions.map { it.label })
        rule.runOnIdle { actions.first { it.label == "Previous map style" }.action() }
        rule.runOnIdle { assertEquals(listOf("cube-3d"), selected) }
    }
}
