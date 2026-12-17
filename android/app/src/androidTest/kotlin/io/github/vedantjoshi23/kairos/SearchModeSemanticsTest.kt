package io.github.vedantjoshi23.kairos

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.vedantjoshi23.kairos.core.designsystem.KairosTheme
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.places.api.Place
import io.github.vedantjoshi23.kairos.feature.places.domain.PlaceSearch
import io.github.vedantjoshi23.kairos.feature.places.domain.PlacesAnswer
import io.github.vedantjoshi23.kairos.feature.places.domain.PlacesPort
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicInteger

/**
 * M3 in the search panel (FEAT-COMMUTE-MODE §3 and §7; FEAT-PLACE-SEARCH v1.2.0): the mode is an
 * icon button inside the field with the mode's TalkBack words, the placeholder follows the mode,
 * and a mode change re-ranks the shown results in place, asking again only for a boost query.
 */
@RunWith(AndroidJUnit4::class)
class SearchModeSemanticsTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val town = Place("Ankleshwar", null, LatLng(21.63, 73.0), "place", "town")
    private val junction = Place("Ankleshwar Junction", null, LatLng(21.6264, 73.0152), "railway", "station")
    private val busStop = Place("Ankleshwar bus stop", null, LatLng(21.62, 73.01), "highway", "bus_stop")

    /** A port with no boost query: every answer is the primary search alone. */
    private val requests = AtomicInteger()
    private val port = object : PlacesPort {
        override suspend fun search(query: String, bias: LatLng?, limit: Int): PlacesAnswer<List<Place>> {
            requests.incrementAndGet()
            return PlacesAnswer.Ok(listOf(town, busStop, junction), "Search by Photon")
        }

        override suspend fun reverse(at: LatLng): PlacesAnswer<Place?> = PlacesAnswer.Offline
    }

    private fun panel(start: TravelMode) {
        rule.setContent {
            KairosTheme {
                var mode by remember { mutableStateOf<TravelMode?>(start) }
                val places = remember { PlaceSearch(port) }
                ModeSearchPanel(places, mode, { mode = it }, { null }, { null }, onPick = {}, onClose = {})
            }
        }
    }

    private fun top(text: String) = rule.onNodeWithText(text).getUnclippedBoundsInRoot().top

    private fun choose(current: String, next: String) {
        rule.onNodeWithContentDescription("Travel mode: $current. Double-tap to change.").performClick()
        rule.onNodeWithText(next).performClick()
    }

    @Test fun theModeIsA48DpButtonInsideTheFieldAndThePlaceholderFollowsIt() {
        panel(TravelMode.RAIL)
        rule.onNodeWithText("Search stations and places").assertExists()
        rule.onNodeWithContentDescription("Travel mode: Rail. Double-tap to change.").assertTouchHeightIsEqualTo(48.dp)
        val field = rule.onNode(hasSetTextAction()).getUnclippedBoundsInRoot()
        val button = rule.onNodeWithContentDescription("Travel mode: Rail. Double-tap to change.").getUnclippedBoundsInRoot()
        assertTrue("the mode button sits inside the field", button.top >= field.top && button.bottom <= field.bottom)
        choose("Rail", "Road")
        rule.onNodeWithText("Search stops and places").assertExists()
    }

    /** Bug 20: on a tablet the results are not a narrow strip; they span the panel and are never narrower than the field. */
    @Test fun resultsSpanTheWidePanelAndAreNotNarrowerThanTheField() {
        rule.setContent {
            KairosTheme {
                val places = remember { PlaceSearch(port) }
                Box(androidx.compose.ui.Modifier.requiredWidth(1200.dp)) {
                    ModeSearchPanel(places, TravelMode.RAIL, {}, { null }, { null }, onPick = {}, onClose = {})
                }
            }
        }
        rule.onNode(hasSetTextAction()).performTextInput("ankleshwar")
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Ankleshwar Junction").fetchSemanticsNodes().isNotEmpty() }
        val field = rule.onNode(hasSetTextAction()).getUnclippedBoundsInRoot()
        val row = rule.onNodeWithText("Ankleshwar Junction").getUnclippedBoundsInRoot()
        assertTrue("results (${row.width}) are at least as wide as the field (${field.width})", row.width >= field.width)
        assertTrue("results use more than half the width (${row.width})", row.width > 600.dp)
    }

    @Test fun aModeChangeReRanksInPlaceAndAsksAgainOnlyForABoostQuery() {
        panel(TravelMode.RAIL)
        rule.onNode(hasSetTextAction()).performTextInput("ankleshwar")
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Ankleshwar Junction").fetchSemanticsNodes().isNotEmpty() }
        assertTrue("Rail: the station first", top("Ankleshwar Junction") < top("Ankleshwar"))
        val sent = requests.get()
        // Walk has no boost query: the rows re-rank on the device (no origin: provider order).
        choose("Rail", "Walk")
        rule.waitUntil(2_000) { top("Ankleshwar") < top("Ankleshwar Junction") }
        rule.waitForIdle()
        assertEquals("re-ranking sent nothing", sent, requests.get())
        // Road has one: the bus stop comes first at once, and the query goes out again for it.
        choose("Walk", "Road")
        rule.waitUntil(2_000) { top("Ankleshwar bus stop") < top("Ankleshwar") }
        rule.waitUntil(5_000) { requests.get() == sent + 1 }
    }
}
