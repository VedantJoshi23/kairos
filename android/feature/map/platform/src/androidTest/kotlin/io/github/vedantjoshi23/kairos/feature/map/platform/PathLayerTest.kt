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
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.geojson.LineString
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * The errand path on a real map (slice E5; DOM-MAP v1.1.0 §4; ADR-0012 point 3): one straight
 * line in the planned order, under the markers, from its own GeoJSON source and never the
 * skin's `boundary` source-layer (Law 12), redrawn in place when the stops change.
 */
@RunWith(AndroidJUnit4::class)
class PathLayerTest {
    @get:Rule val rule = createComposeRule()

    // You, then stops 1, 2 and 3 (lat, lon), in the planned order: not sorted by either axis.
    private val path = listOf(19.10 to 72.90, 19.02 to 72.84, 19.20 to 72.95, 19.05 to 72.80)

    @Test fun theLineRunsThroughThePointsInTheGivenOrder() {
        val features = pathCollection(path).features()!!
        assertEquals(1, features.size)
        val coords = (features[0].geometry() as LineString).coordinates()
        assertEquals(path, coords.map { it.latitude() to it.longitude() })
        // One point (only "You", or one stop with no fix) draws nothing.
        assertEquals(0, pathCollection(listOf(19.0 to 72.8)).features()!!.size)
        assertEquals(0, pathCollection(emptyList()).features()!!.size)
    }

    @Test fun theLayerSitsUnderTheMarkersOnItsOwnSourceAndIsRedrawnInPlace() {
        val style = loadStyle()
        rule.runOnUiThread {
            // As KairosMap draws on a skin load: the path points with the markers.
            drawOverlaysForTest(style, withPath(path))
            // A reorder, a new stop or a stop done: the same layers, new geometry.
            drawOverlaysForTest(style, withPath(path.reversed()))
            drawOverlaysForTest(style, withPath(emptyList()))
            drawOverlaysForTest(style, withPath(path))
        }
        rule.runOnIdle {
            val ids = style.layers.map { it.id }
            assertEquals(1, ids.count { it == PATH_LAYER })
            assertEquals(1, ids.count { it == PATH_CASING_LAYER })
            assertTrue("casing under the line", ids.indexOf(PATH_CASING_LAYER) < ids.indexOf(PATH_LAYER))
            assertTrue("the line under the markers", ids.indexOf(PATH_LAYER) < ids.indexOf(MARKER_BASE_LAYER))
            for (id in listOf(PATH_LAYER, PATH_CASING_LAYER)) {
                val layer = style.getLayer(id) as LineLayer
                assertEquals(PATH_SOURCE, layer.sourceId)
                // No source-layer at all, so never "boundary" (Law 12).
                assertTrue(layer.sourceLayer.isNullOrEmpty())
            }
            assertNotNull(style.getSource(PATH_SOURCE))
        }
    }

    @Test fun aPathDrawnAfterTheMarkersStillGoesUnderThem() {
        val style = loadStyle()
        rule.runOnUiThread {
            drawOverlaysForTest(style, listOf(Overlay("me", Overlay.Kind.ME, 19.1, 72.9, "You")))
            drawPath(style, path)
        }
        rule.runOnIdle {
            val ids = style.layers.map { it.id }
            assertTrue(ids.indexOf(PATH_LAYER) < ids.indexOf(MARKER_BASE_LAYER))
        }
    }

    @Test fun aRoadLineIsSolidAndAStraightLineDashedOnTheSameSource() {
        val style = loadStyle()
        fun visibility(id: String) = (style.getLayer(id) as LineLayer).visibility.value
        rule.runOnUiThread { drawOverlaysForTest(style, withPath(path, kind = Overlay.Kind.ROAD_PATH)) }
        rule.runOnIdle {
            assertEquals(Property.VISIBLE, visibility(ROAD_PATH_LAYER))
            assertEquals(Property.NONE, visibility(PATH_LAYER))
            assertEquals(PATH_SOURCE, (style.getLayer(ROAD_PATH_LAYER) as LineLayer).sourceId)
            val ids = style.layers.map { it.id }
            assertTrue("the road line under the markers", ids.indexOf(ROAD_PATH_LAYER) < ids.indexOf(MARKER_BASE_LAYER))
        }
        // Offline, the same stops fall back to the dashed straight line.
        rule.runOnUiThread { drawOverlaysForTest(style, withPath(path)) }
        rule.runOnIdle {
            assertEquals(Property.NONE, visibility(ROAD_PATH_LAYER))
            assertEquals(Property.VISIBLE, visibility(PATH_LAYER))
        }
    }

    /** A stop marker, then the path points in order, as app/ passes them. */
    private fun withPath(points: List<Pair<Double, Double>>, kind: Overlay.Kind = Overlay.Kind.PATH) =
        listOf(Overlay("s1", Overlay.Kind.DESTINATION, 19.02, 72.84, "1 · A")) +
            points.mapIndexed { i, p -> Overlay("path-$i", kind, p.first, p.second, "") }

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
