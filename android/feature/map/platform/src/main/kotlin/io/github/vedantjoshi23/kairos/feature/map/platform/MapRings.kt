package io.github.vedantjoshi23.kairos.feature.map.platform

import android.animation.ValueAnimator
import android.view.animation.PathInterpolator
import io.github.vedantjoshi23.kairos.feature.map.domain.GeoCircle
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.Layer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon

/*
 * Circles drawn from the overlays: the accuracy halo around "You" (P1-10) and the alarm radius
 * preview (UX-19). Both are our own GeoJSON geometry on their own source, so they never use the
 * skin's `boundary` source-layer (Law 12), and a radius is a straight-line distance (Law 2).
 */

internal const val RING_SOURCE = "kairos-rings"
internal const val ACCURACY_FILL_LAYER = "kairos-accuracy-fill"
internal const val ACCURACY_EDGE_LAYER = "kairos-accuracy-edge"
internal const val RADIUS_CASING_LAYER = "kairos-radius-casing"
internal const val RADIUS_LAYER = "kairos-radius"
internal const val RADIUS_LABEL_LAYER = "kairos-radius-labels"
private const val RADIUS_LABEL_KIND = "RADIUS_LABEL"

private const val AMBER = "#FFB547"
private const val INK = "#0E1A24"
private const val TEAL = "#14A3AD"

/** A halo smaller than this reads as noise under the 13 dp "You" dot, so it is not drawn. */
internal const val MIN_HALO_M = 8.0

/** A fix this poor would cover the map; the halo stops growing here. */
internal const val MAX_HALO_M = 5_000.0

private fun ring(lat: Double, lon: Double, radiusM: Double): List<Point> = GeoCircle.ring(lat, lon, radiusM).map { Point.fromLngLat(it.second, it.first) }

/** The features of every [Overlay.Kind.ACCURACY] and [Overlay.Kind.RADIUS] overlay. */
internal fun ringFeatures(overlays: List<Overlay>): List<Feature> = overlays.flatMap { o ->
    when {
        o.kind == Overlay.Kind.ACCURACY && o.radiusM >= MIN_HALO_M ->
            listOf(
                Feature.fromGeometry(Polygon.fromLngLats(listOf(ring(o.lat, o.lon, o.radiusM.coerceAtMost(MAX_HALO_M))))).also {
                    it.addStringProperty("kind", Overlay.Kind.ACCURACY.name)
                },
            )
        o.kind == Overlay.Kind.RADIUS && o.radiusM > 0.0 -> {
            val top = GeoCircle.north(o.lat, o.lon, o.radiusM)
            listOf(
                Feature.fromGeometry(LineString.fromLngLats(ring(o.lat, o.lon, o.radiusM))).also {
                    it.addStringProperty("kind", Overlay.Kind.RADIUS.name)
                    it.addNumberProperty("alpha", o.alpha)
                    it.addNumberProperty("casingAlpha", o.alpha * 0.45f)
                },
                Feature.fromGeometry(Point.fromLngLat(top.second, top.first)).also {
                    it.addStringProperty("kind", RADIUS_LABEL_KIND)
                    it.addStringProperty("label", o.label)
                    it.addNumberProperty("alpha", o.alpha)
                },
            )
        }
        else -> emptyList()
    }
}

private fun kindIs(name: String): Expression = Expression.eq(Expression.get("kind"), name)

/** Adds [layer] under the markers when they exist, else on top (the markers then go over it). */
private fun addUnderMarkers(style: Style, layer: Layer) {
    if (style.getLayer(MARKER_BASE_LAYER) != null) style.addLayerBelow(layer, MARKER_BASE_LAYER) else style.addLayer(layer)
}

/** Draws, or redraws in place, the halo and the radius circles. Never moves the camera. */
internal fun drawRings(style: Style, overlays: List<Overlay>) {
    val collection = FeatureCollection.fromFeatures(ringFeatures(overlays))
    val existing = style.getSourceAs<GeoJsonSource>(RING_SOURCE)
    if (existing != null) {
        existing.setGeoJson(collection)
        return
    }
    style.addSource(GeoJsonSource(RING_SOURCE, collection))
    addRingLayers(style)
}

private fun addRingLayers(style: Style) {
    addUnderMarkers(
        style,
        FillLayer(ACCURACY_FILL_LAYER, RING_SOURCE).withProperties(
            PropertyFactory.fillColor(TEAL),
            PropertyFactory.fillOpacity(0.16f),
        ).withFilter(kindIs(Overlay.Kind.ACCURACY.name)),
    )
    addUnderMarkers(
        style,
        LineLayer(ACCURACY_EDGE_LAYER, RING_SOURCE).withProperties(
            PropertyFactory.lineColor(TEAL),
            PropertyFactory.lineWidth(1.5f),
            PropertyFactory.lineOpacity(0.55f),
        ).withFilter(kindIs(Overlay.Kind.ACCURACY.name)),
    )
    // An Ink casing under the amber dashes, so the circle reads on every skin (UX-BRIEF §1.3 rule 5).
    addUnderMarkers(
        style,
        LineLayer(RADIUS_CASING_LAYER, RING_SOURCE).withProperties(
            PropertyFactory.lineColor(INK),
            PropertyFactory.lineWidth(4f),
            PropertyFactory.lineOpacity(Expression.get("casingAlpha")),
        ).withFilter(kindIs(Overlay.Kind.RADIUS.name)),
    )
    addUnderMarkers(
        style,
        LineLayer(RADIUS_LAYER, RING_SOURCE).withProperties(
            PropertyFactory.lineColor(AMBER),
            PropertyFactory.lineWidth(2f),
            PropertyFactory.lineDasharray(arrayOf(2f, 2f)),
            PropertyFactory.lineOpacity(Expression.get("alpha")),
        ).withFilter(kindIs(Overlay.Kind.RADIUS.name)),
    )
    style.addLayer(
        SymbolLayer(RADIUS_LABEL_LAYER, RING_SOURCE).withProperties(
            PropertyFactory.textField(Expression.get("label")),
            PropertyFactory.textFont(arrayOf("NotoSans-Regular")),
            PropertyFactory.textSize(12f),
            PropertyFactory.textOffset(arrayOf(0f, -0.9f)),
            PropertyFactory.textColor(INK),
            PropertyFactory.textHaloColor("#FFFFFF"),
            PropertyFactory.textHaloWidth(2f),
            PropertyFactory.textOpacity(Expression.get("alpha")),
            PropertyFactory.textAllowOverlap(true),
        ).withFilter(kindIs(RADIUS_LABEL_KIND)),
    )
}

internal const val PIN_RIPPLE_LAYER = "kairos-pin-ripple"
private const val DESTINATION_RING_LAYER = "kairos-destination"
private const val DESTINATION_DOT_LAYER = "kairos-destination-dot"
private const val DESTINATION_EDGE_LAYER = MARKER_BASE_LAYER

/**
 * The pin-drop animation (P1-10; UX-BRIEF §1.8): the destination marker drops 24 dp into place and
 * grows from 60% over 220 ms (emphasized decelerate), and one ring ripples out to 32 dp over 400 ms.
 * It plays when a destination appears or moves, never on a redraw of the same pin, and never when
 * [animate] is false (the in-app Reduce motion or the system's animations off; UX-13). The animator
 * is also scaled by the system animator duration, so a scale of 0 skips it too.
 */
internal class PinDropAnimator {
    private var lastKey: Pair<Double, Double>? = null
    private var running: List<ValueAnimator> = emptyList()

    fun onOverlays(style: Style, overlays: List<Overlay>, animate: Boolean, current: () -> Boolean = { true }) {
        val pin = overlays.firstOrNull { it.id == DESTINATION_ID && it.kind == Overlay.Kind.DESTINATION }
        val key = pin?.let { it.lat to it.lon }
        val dropped = key != null && key != lastKey
        lastKey = key
        if (!dropped || !animate || !style.isFullyLoaded) return
        running.forEach { it.cancel() }
        ensureRipple(style)
        running = listOf(drop(style, current), ripple(style, current))
        running.forEach { it.start() }
    }

    fun cancel() {
        running.forEach { it.cancel() }
        running = emptyList()
    }

    private fun ensureRipple(style: Style) {
        if (style.getLayer(PIN_RIPPLE_LAYER) != null || style.getLayer(DESTINATION_DOT_LAYER) == null) return
        style.addLayerAbove(
            CircleLayer(PIN_RIPPLE_LAYER, OVERLAY_SOURCE).withProperties(
                PropertyFactory.circleRadius(0f),
                PropertyFactory.circleOpacity(0f),
                PropertyFactory.circleStrokeColor(AMBER),
                PropertyFactory.circleStrokeWidth(2f),
                PropertyFactory.circleStrokeOpacity(0f),
            ).withFilter(kindIs(Overlay.Kind.DESTINATION.name)),
            DESTINATION_DOT_LAYER,
        )
    }

    private fun drop(style: Style, current: () -> Boolean): ValueAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = DROP_MS
        interpolator = DECELERATE
        addUpdateListener { a ->
            if (!alive(style, current)) return@addUpdateListener cancel()
            val t = a.animatedFraction
            val scale = 0.6f + 0.4f * t
            val lift = -24f * (1f - t)
            style.getLayer(DESTINATION_EDGE_LAYER)?.setProperties(
                PropertyFactory.circleRadius(14f * scale),
                PropertyFactory.circleStrokeWidth(8f * scale),
                PropertyFactory.circleTranslate(arrayOf(0f, lift)),
            )
            style.getLayer(DESTINATION_RING_LAYER)?.setProperties(
                PropertyFactory.circleRadius(14f * scale),
                PropertyFactory.circleStrokeWidth(4f * scale),
                PropertyFactory.circleTranslate(arrayOf(0f, lift)),
            )
            style.getLayer(DESTINATION_DOT_LAYER)?.setProperties(
                PropertyFactory.circleRadius(5f * scale),
                PropertyFactory.circleTranslate(arrayOf(0f, lift)),
            )
        }
    }

    private fun ripple(style: Style, current: () -> Boolean): ValueAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = RIPPLE_MS
        interpolator = DECELERATE
        addUpdateListener { a ->
            if (!alive(style, current)) return@addUpdateListener cancel()
            val t = a.animatedFraction
            style.getLayer(PIN_RIPPLE_LAYER)?.setProperties(
                PropertyFactory.circleRadius(32f * t),
                PropertyFactory.circleStrokeOpacity(0.6f * (1f - t)),
            )
        }
    }

    /** A frame may touch [style] only while it is still the loaded style of the live generation (bug 14). */
    private fun alive(style: Style, current: () -> Boolean) = current() && style.isFullyLoaded

    private companion object {
        const val DROP_MS = 220L
        const val RIPPLE_MS = 400L

        /** Emphasized decelerate, cubic-bezier(0.05, 0.7, 0.1, 1.0) (UX-BRIEF §1.8). */
        val DECELERATE = PathInterpolator(0.05f, 0.7f, 0.1f, 1f)
    }
}

/** The overlay id the home screen gives the pin. */
internal const val DESTINATION_ID = "destination"
