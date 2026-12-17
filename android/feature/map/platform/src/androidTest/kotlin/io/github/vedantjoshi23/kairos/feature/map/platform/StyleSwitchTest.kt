package io.github.vedantjoshi23.kairos.feature.map.platform

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.viewinterop.AndroidView
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.maplibre.android.MapLibre
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Bug 14 (QA, foldable): switching the map skin and then folding the device (the activity is
 * recreated) crashed the app with "Calling getLayer when a newer style is loading". An uncaught
 * exception on the main thread ends the instrumentation run, so these tests passing means no style
 * access escaped: the pin animation stops with its style, and a recreation during a switch loads
 * the newest style.
 */
@RunWith(AndroidJUnit4::class)
class StyleSwitchTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val pin = Overlay(DESTINATION_ID, Overlay.Kind.DESTINATION, 19.02, 72.84, "Dropped pin")

    @Test fun aSwitchWhileThePinDropPlaysLeavesTheOldStyleAlone() {
        var view: MapView? = null
        rule.setContent {
            AndroidView(
                factory = { ctx ->
                    MapLibre.getInstance(ctx)
                    MapView(ctx).also {
                        it.onCreate(Bundle())
                        it.onStart()
                        it.onResume()
                        view = it
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
        val gate = StyleGate()
        val animator = PinDropAnimator()
        val first = CountDownLatch(1)
        var styleA: Style? = null
        rule.runOnIdle {
            view!!.getMapAsync { map ->
                map.setStyle(Style.Builder().fromJson(styleJson("#E8DCC0"))) {
                    styleA = it
                    first.countDown()
                }
            }
        }
        assertTrue(first.await(30, TimeUnit.SECONDS))
        val generation = gate.current
        rule.runOnUiThread {
            drawOverlaysForTest(styleA!!, listOf(pin))
            animator.onOverlays(styleA!!, listOf(pin), animate = true) { gate.isCurrent(generation) }
        }
        val second = CountDownLatch(1)
        rule.runOnUiThread {
            // The switch starts while the 220 ms drop is mid-frame: the old Style is stale from here on.
            gate.beginSwitch()
            view!!.getMapAsync { map ->
                map.setStyle(Style.Builder().fromJson(styleJson("#102030"))) { second.countDown() }
            }
        }
        assertTrue(second.await(30, TimeUnit.SECONDS))
        Thread.sleep(700) // every remaining animator frame has run against the stale style
        assertFalse("the animation is stale", gate.isCurrent(generation))
    }

    @Test fun aFoldDuringASkinSwitchRecreatesTheMapOnTheNewestStyle() {
        var json by mutableStateOf(styleJson("#E8DCC0"))
        var overlays by mutableStateOf(listOf(pin))
        rule.setContent {
            KairosMap(
                styleJson = json,
                overlays = overlays,
                showGrid = true,
                tilted = false,
                camera = null,
                animate = true,
                topPaddingDp = 0,
                bottomPaddingPx = 0,
                attributionBottomPx = 0,
                attributionTint = 0,
                onLongPress = { _, _ -> },
                onBearingChange = {},
                onUserPan = {},
                onError = { throw AssertionError("the map reported an error: $it") },
                modifier = Modifier.fillMaxSize(),
            )
        }
        rule.waitForIdle()
        // Three switches in a row, then the fold lands before the last has finished loading.
        for (color in listOf("#102030", "#304050", "#506070")) {
            rule.runOnUiThread { json = styleJson(color) }
            Thread.sleep(40)
        }
        rule.runOnUiThread { overlays = listOf(pin.copy(lat = 19.03)) }
        rule.activityRule.scenario.recreate()
        rule.runOnUiThread { json = styleJson("#708090") }
        rule.activityRule.scenario.recreate()
        rule.waitForIdle()
        Thread.sleep(1_500) // frames, load callbacks and idle listeners of the old and new maps
        rule.waitForIdle()
    }

    private fun styleJson(color: String) =
        """{"version":8,"sources":{},"layers":[{"id":"bg","type":"background","paint":{"background-color":"$color"}}]}"""
}
