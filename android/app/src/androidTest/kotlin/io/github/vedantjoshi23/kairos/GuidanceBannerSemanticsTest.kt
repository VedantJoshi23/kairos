package io.github.vedantjoshi23.kairos

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.vedantjoshi23.kairos.core.designsystem.KairosTheme
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.map.ui.LocateFab
import io.github.vedantjoshi23.kairos.feature.map.ui.LocateState
import io.github.vedantjoshi23.kairos.feature.routing.api.GuidanceApi
import io.github.vedantjoshi23.kairos.feature.routing.api.GuidanceBanner
import io.github.vedantjoshi23.kairos.feature.routing.api.GuidancePhase
import io.github.vedantjoshi23.kairos.feature.routing.api.GuidanceState
import io.github.vedantjoshi23.kairos.feature.routing.api.GuidanceStop
import io.github.vedantjoshi23.kairos.feature.routing.api.ManeuverIcon
import io.github.vedantjoshi23.kairos.feature.routing.api.RouteMode
import io.github.vedantjoshi23.kairos.feature.routing.api.VoiceStatus
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The guidance banner through Compose semantics (Law 14; STD-ACCESSIBILITY rules 1-2; DIV-020):
 * one polite announcement per maneuver (not per distance tick), 48 dp labelled controls, the
 * locate-me button as "Re-centre" during a trip, and no truncated distance at 200% font.
 */
@RunWith(AndroidJUnit4::class)
class GuidanceBannerSemanticsTest {
    @get:Rule val rule = createComposeRule()

    private class FakeApi(val state: MutableStateFlow<GuidanceState>) : GuidanceApi {
        var stops = 0
        var nexts = 0
        var muted = 0
        override val guidance = state

        override fun stopGuidance() {
            stops++
        }

        override fun nextStop() {
            nexts++
        }

        override fun setVoice(on: Boolean) {
            muted++
        }

        override fun startGuidance(origin: LatLng, stops: List<GuidanceStop>, mode: RouteMode) = Unit

        override fun onFix(position: LatLng, accuracyM: Double) = Unit

        override fun updateStops(stops: List<GuidanceStop>) = Unit

        override fun changeMode(mode: RouteMode) = Unit

        override fun setAlarmRinging(ringing: Boolean) = Unit
    }

    private fun banner(distance: String, primary: String = "Turn left onto Marine Drive", secondary: String? = null, skip: Boolean = false) =
        GuidanceBanner(distance, primary, secondary, then = null, icon = ManeuverIcon(-90), canSkipStop = skip)

    private fun state(b: GuidanceBanner, phase: GuidancePhase = GuidancePhase.GUIDING, voice: VoiceStatus = VoiceStatus.ON) =
        GuidanceState(phase = phase, banner = b, voice = voice, attribution = "Routing by FOSSGIS")

    private val polite = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)

    private fun show(api: FakeApi, fontScale: Float = 1f) {
        rule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                KairosTheme {
                    val s by api.state.collectAsState()
                    GuidanceBannerCard(GuidanceUi(s, hasFix = true, mode = TravelMode.WALK, api = api, start = {}, overlays = emptyList()))
                }
            }
        }
    }

    @Test fun oneManeuverIsOnePoliteAnnouncementAndTheDistanceTickIsNot() {
        val api = FakeApi(MutableStateFlow(state(banner("350 m"))))
        show(api)
        rule.onAllNodes(polite).assertCountEquals(1)
        rule.onNodeWithText("Turn left onto Marine Drive").assertExists()
        // The distance changes with every fix: it must never be inside the live region, or TalkBack would read it each tick.
        api.state.value = state(banner("200 m"))
        rule.waitForIdle()
        rule.onAllNodes(polite).assertCountEquals(1)
        rule.onNodeWithText("200 m").assertExists()
        assertFalse(texts(polite).any { it.contains("200 m") || it.contains("350 m") })
        // A new maneuver changes the announced text, once.
        api.state.value = state(banner("120 m", primary = "Turn right onto Nariman Point"))
        rule.waitForIdle()
        rule.onAllNodes(polite).assertCountEquals(1)
        assertEquals(listOf("Turn right onto Nariman Point"), texts(polite))
    }

    @Test fun everyControlIsLabelledAndAtLeast48dp() {
        val api = FakeApi(MutableStateFlow(state(banner("350 m", skip = true), phase = GuidancePhase.ARRIVED)))
        show(api)
        listOf("Mute guidance voice", "Next stop", "Stop guidance").forEach { label ->
            rule.onNodeWithText(label).assertHasClickAction().assertHeightIsAtLeast(48.dp)
        }
        rule.onNodeWithText("Mute guidance voice").performClick()
        rule.onNodeWithText("Next stop").performClick()
        rule.onNodeWithText("Stop guidance").performClick()
        rule.runOnIdle { assertEquals(listOf(1, 1, 1), listOf(api.muted, api.nexts, api.stops)) }
    }

    @Test fun aMutedVoiceOffersUnmute() {
        show(FakeApi(MutableStateFlow(state(banner("350 m"), voice = VoiceStatus.MUTED))))
        rule.onNodeWithText("Unmute guidance voice").assertHasClickAction().assertHeightIsAtLeast(48.dp)
    }

    @Test fun restartIsALabelled48dpControlAfterGuidanceStopped() {
        val api = FakeApi(MutableStateFlow(GuidanceState(phase = GuidancePhase.FAILED, notice = "Guidance stopped", canRestart = true)))
        rule.setContent {
            KairosTheme {
                val s by api.state.collectAsState()
                GuidanceCardSection(GuidanceUi(s, hasFix = true, mode = TravelMode.WALK, api = api, start = {}, overlays = emptyList()))
            }
        }
        rule.onNodeWithText("Restart guidance").assertHasClickAction().assertHeightIsAtLeast(48.dp)
    }

    @Test fun locateMeIsReCentreDuringATrip() {
        rule.setContent { KairosTheme { LocateFab(LocateState.RECENTRE) {} } }
        rule.onNodeWithContentDescription("Re-centre", substring = true).assertHasClickAction().assertHeightIsAtLeast(48.dp)
    }

    @Test fun theDistanceIsNeverTruncatedAt200PercentFont() {
        show(FakeApi(MutableStateFlow(state(banner("1.2 km", secondary = "Then keep right at the fork", skip = true)))), fontScale = 2f)
        rule.onNodeWithText("1.2 km").assertExists()
        val results = mutableListOf<TextLayoutResult>()
        rule.onNodeWithText("1.2 km").fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        assertEquals(1, results.size)
        val r = results[0]
        val detail = "width=${r.didOverflowWidth} height=${r.didOverflowHeight} lines=${r.lineCount} size=${r.size} text=${r.layoutInput.text.text}"
        // The distance has no line limit and no ellipsis: it stays whole on its own line and on screen (a wrap or an ellipsis would be a truncation).
        rule.onNodeWithText("1.2 km").assertIsDisplayed()
        assertFalse("the distance is clipped vertically: $detail", r.didOverflowHeight)
        assertEquals(detail, 1, r.lineCount)
        assertFalse("the distance is ellipsized: $detail", r.isLineEllipsized(0))
        rule.onNodeWithText("Stop guidance").assertHasClickAction()
    }

    /** The text of each node matching [m], in the merged tree. */
    private fun texts(m: SemanticsMatcher): List<String> =
        rule.onAllNodes(m).fetchSemanticsNodes().map { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString(" ") { it.text } }
}
