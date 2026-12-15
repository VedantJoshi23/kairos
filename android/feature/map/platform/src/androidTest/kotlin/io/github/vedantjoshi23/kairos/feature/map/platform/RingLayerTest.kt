package io.github.vedantjoshi23.kairos.feature.map.platform

import android.os.Bundle
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.viewinterop.AndroidView
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.maplibre.android.MapLibre
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.LineLayer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * The accuracy halo and the alarm radius circles on a real map (P1-10, UX-19): geometry on their
 * own GeoJSON source, never the skin's `boundary` source-layer (Law 12), under the markers, redrawn
 * in place, and gone when their overlays go.
 */
@RunWith(AndroidJUnit4::class)
class RingLayerTest {
    @get:Rule val rule = createComposeRule()

    private val me = Overlay("me", Overlay.Kind.ME, 19.10, 72.90, "You")
    private val halo = Overlay("me-accuracy", Overlay.Kind.ACCURACY, 19.10, 72.90, "", radiusM = 120.0)
    private val ring = Overlay("radius-0-0", Overlay.Kind.RADIUS, 19.02, 72.84, "1 · 10 km", radiusM = 10_000.0, alpha = 0.7f)

    @Test fun aHaloIsOneRingAndACircleIsARingWithItsLabelAtTheNorthPoint() {
        assertEquals(1, ringFeatures(listOf(halo)).size)
        assertEquals(0, ringFeatures(listOf(halo.copy(radiusM = 2.0))).size) // too small to read
        val circle = ringFeatures(listOf(ring))
        assertEquals(2, circle.size)
        assertEquals("1 · 10 km", circle.last().getStringProperty("label"))
        assertEquals(0, ringFeatures(listOf(me, ring.copy(radiusM = 0.0))).size)
    }

    @Test fun theLayersSitUnderTheMarkersOnTheirOwnSourceAndAreRedrawnInPlace() {
        val style = loadStyle()
        rule.runOnUiThread {
            drawOverlaysForTest(style, listOf(me, halo, ring))
            drawOverlaysForTest(style, listOf(me, halo.copy(radiusM = 300.0), ring.copy(radiusM = 5_000.0)))
            drawOverlaysForTest(style, listOf(me))
            drawOverlaysForTest(style, listOf(me, ring))
        }
        rule.runOnIdle {
            val ids = style.layers.map { it.id }
            for (id in listOf(ACCURACY_FILL_LAYER, ACCURACY_EDGE_LAYER, RADIUS_CASING_LAYER, RADIUS_LAYER)) {
                assertEquals(1, ids.count { it == id })
                assertTrue("$id under the markers", ids.indexOf(id) < ids.indexOf(MARKER_BASE_LAYER))
            }
            assertTrue("the casing under the dashes", ids.indexOf(RADIUS_CASING_LAYER) < ids.indexOf(RADIUS_LAYER))
            assertEquals(RING_SOURCE, (style.getLayer(RADIUS_LAYER) as LineLayer).sourceId)
            // No source-layer at all, so never "boundary" (Law 12).
            assertTrue((style.getLayer(RADIUS_LAYER) as LineLayer).sourceLayer.isNullOrEmpty())
            assertNotNull(style.getSource(RING_SOURCE))
        }
    }

    @Test fun thePinDropPlaysOnceForANewPinAndNeverWhenMotionIsReduced() {
        val style = loadStyle()
        val pin = Overlay(DESTINATION_ID, Overlay.Kind.DESTINATION, 19.02, 72.84, "Dropped pin")
        rule.runOnUiThread { drawOverlaysForTest(style, listOf(pin)) }
        val still = PinDropAnimator()
        rule.runOnUiThread { still.onOverlays(style, listOf(pin), animate = false) }
        rule.runOnIdle { assertTrue("no ripple layer when reduced", style.getLayer(PIN_RIPPLE_LAYER) == null) }
        val moving = PinDropAnimator()
        rule.runOnUiThread { moving.onOverlays(style, listOf(pin), animate = true) }
        rule.runOnIdle { assertNotNull(style.getLayer(PIN_RIPPLE_LAYER)) }
        // The same pin redrawn is not a new drop; removing it and dropping again is.
        rule.runOnUiThread {
            moving.cancel()
            moving.onOverlays(style, listOf(pin), animate = true)
            moving.onOverlays(style, emptyList(), animate = true)
            moving.onOverlays(style, listOf(pin), animate = true)
            moving.cancel()
        }
    }

    /** A real MapView with an offline style (a background only), on the test activity. */
    private fun loadStyle(): Style {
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
        val loaded = CountDownLatch(1)
        var style: Style? = null
        rule.runOnIdle {
            view!!.getMapAsync { map ->
                map.setStyle(Style.Builder().fromJson(OFFLINE_STYLE)) {
                    style = it
                    loaded.countDown()
                }
            }
        }
        assertTrue("the style loads", loaded.await(30, TimeUnit.SECONDS))
        return style!!
    }

    private companion object {
        const val OFFLINE_STYLE = """{"version":8,"sources":{},"layers":[{"id":"bg","type":"background","paint":{"background-color":"#E8DCC0"}}]}"""
    }
}
