package io.github.vedantjoshi23.kairos.feature.map.platform

import android.content.Context
import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import io.github.vedantjoshi23.kairos.feature.map.domain.SkinMeta
import io.github.vedantjoshi23.kairos.feature.map.domain.SkinMetaParser
import io.github.vedantjoshi23.kairos.feature.map.domain.StyleFlattener
import io.github.vedantjoshi23.kairos.feature.map.domain.StyleGuard
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow

/**
 * A marker drawn over the map, passed in by app/. Kinds differ by shape and label, never
 * by colour alone (STD-ACCESSIBILITY rule 3).
 */
data class Overlay(
    val id: String,
    val kind: Kind,
    val lat: Double,
    val lon: Double,
    val label: String,
    /** The circle's radius in metres, for [Kind.ACCURACY] and [Kind.RADIUS]. */
    val radiusM: Double = 0.0,
    /** The circle's opacity, 0 to 1, for [Kind.RADIUS]. */
    val alpha: Float = 1f,
) {
    enum class Kind {
        ME,
        DESTINATION,

        /** A point of the errand path (slice E5): the PATH points, in list order, draw one line with no marker or label. */
        PATH,

        /** A point of a road line (slice R1): like [PATH], but drawn solid, because it follows the roads. */
        ROAD_PATH,

        /** The accuracy halo around "You" (P1-10): a soft circle of [radiusM], with no marker or label of its own. */
        ACCURACY,

        /** One alarm's radius preview (UX-19): a dashed amber circle of [radiusM] around its stop, labelled with [label]. */
        RADIUS,
    }
}

object SkinAssets {
    /** Every bundled skin, read from its meta.json (STD-SKINS rule 3). */
    fun catalog(context: Context): List<SkinMeta> =
        (context.assets.list("") ?: emptyArray()).mapNotNull { dir ->
            runCatching { context.assets.open("$dir/meta.json").bufferedReader().use { SkinMetaParser.parse(it.readText()) } }.getOrNull()
        }.sortedBy { it.id }

    /** Bundled style through the runtime boundary guard (Law 12); 3D skins flattened on request (C1). */
    fun load(context: Context, skin: SkinMeta, tileUrl: String, flatten: Boolean): String {
        val raw = context.assets.open("${skin.id}/style.json").bufferedReader().use { it.readText() }
        val guarded = StyleGuard.prepare(raw, tileUrl, "asset://glyphs/{fontstack}/{range}.pbf").styleJson
        return if (skin.is3D && flatten) StyleFlattener.flatten(guarded) else guarded
    }
}

/** A one-shot camera move; a new [id] re-runs the same kind of move. */
sealed interface CameraRequest {
    val id: Long

    /** Centre on a point, zooming in to at least [minZoom]. */
    data class Center(val lat: Double, val lon: Double, val minZoom: Double, override val id: Long = System.nanoTime()) : CameraRequest

    /**
     * Fit every point in view. [reserveBottomPx] keeps at least that much of the map's bottom edge clear, for a
     * form sheet that covers it (UX-19); the larger of it and the bottom slot's height applies.
     */
    data class Fit(
        val points: List<Pair<Double, Double>>,
        val reserveBottomPx: Int = 0,
        /**
         * Re-fits as the top bar or the bottom slot settles, for [FIT_SETTLE_WINDOW_MS] after the request: a trip's
         * card or a guidance banner arrives after the request, and must not end up covering the points.
         */
        val settle: Boolean = false,
        override val id: Long = System.nanoTime(),
    ) : CameraRequest

    /** Zoom in to at least [zoom], keeping the centre (the 2D/3D button, so 3D buildings show). */
    data class ZoomAtLeast(val zoom: Double, override val id: Long = System.nanoTime()) : CameraRequest

    /**
     * Guidance follow mode (DOM-MAP v1.1.0 §4): centre on the point with the map turned to
     * [bearing], zoomed in to at least [minZoom], tilted when 3D is drawn. Reduced motion jumps
     * (the same [animate] flag as every other move).
     */
    data class Follow(val lat: Double, val lon: Double, val bearing: Double, val minZoom: Double, override val id: Long = System.nanoTime()) : CameraRequest

    /** Bearing back to north; in 2D the tilt goes back to 0 too. */
    data class North(override val id: Long = System.nanoTime()) : CameraRequest

    /**
     * Keep a point in view above the bottom slot (a dropped pin under its card): the camera
     * moves only while the point is hidden, centring it in the space left, at the same zoom.
     * It is re-checked as the slot grows, for [REVEAL_WINDOW_MS] after the request. With [minZoom] it also
     * zooms in to at least that, once, even when the point is already in view (a picked search result).
     */
    data class Reveal(val lat: Double, val lon: Double, val minZoom: Double? = null, override val id: Long = System.nanoTime()) : CameraRequest
}

/** How long a [CameraRequest.Reveal] follows the bottom slot's height while its card opens. */
private const val REVEAL_WINDOW_MS = 1_500L

@Composable
fun KairosMap(
    styleJson: String,
    overlays: List<Overlay>,
    showGrid: Boolean,
    tilted: Boolean,
    camera: CameraRequest?,
    animate: Boolean,
    topPaddingDp: Int,
    bottomPaddingPx: Int,
    attributionBottomPx: Int,
    attributionTint: Int,
    onLongPress: (lat: Double, lon: Double) -> Unit,
    onBearingChange: (Float) -> Unit,
    onUserPan: () -> Unit,
    onError: (Throwable) -> Unit,
    modifier: Modifier = Modifier,
    onCameraIdle: (lat: Double, lon: Double) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val density = context.resources.displayMetrics.density
    // Error boundary: native map start-up failures surface as an error, not a crash.
    val created = remember {
        runCatching {
            MapLibre.getInstance(context)
            MapView(context).also { it.onCreate(Bundle()) }
        }
    }
    val mapView = created.getOrNull()
    if (mapView == null) {
        LaunchedEffect(Unit) { onError(created.exceptionOrNull() ?: IllegalStateException("map unavailable")) }
        return
    }
    val currentOverlays = rememberUpdatedState(overlays)
    val currentGrid = rememberUpdatedState(showGrid)
    val currentLongPress = rememberUpdatedState(onLongPress)
    val currentBearing = rememberUpdatedState(onBearingChange)
    val currentPan = rememberUpdatedState(onUserPan)
    val currentIdle = rememberUpdatedState(onCameraIdle)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    AndroidView(factory = {
        mapView.getMapAsync { map ->
            // Attribution stays visible on every map view (R11); the logo and built-in compass are off.
            map.uiSettings.isAttributionEnabled = true
            map.uiSettings.isLogoEnabled = false
            map.uiSettings.isCompassEnabled = false
            map.cameraPosition = CameraPosition.Builder().target(LatLng(22.0, 79.0)).zoom(4.0).build()
            map.addOnMapLongClickListener { p ->
                currentLongPress.value(p.latitude, p.longitude)
                true
            }
            map.addOnCameraIdleListener {
                map.style?.let { s -> drawGrid(map, s, currentGrid.value) }
                map.cameraPosition.target?.let { t -> currentIdle.value(t.latitude, t.longitude) }
            }
            map.addOnCameraMoveListener { currentBearing.value(map.cameraPosition.bearing.toFloat()) }
            map.addOnCameraMoveStartedListener { reason ->
                if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) currentPan.value()
            }
        }
        mapView
    }, modifier = modifier)

    // The attribution "i" rides above whatever occupies the bottom slot (STD-SKINS rule 4).
    LaunchedEffect(attributionBottomPx, attributionTint) {
        mapView.getMapAsync { map ->
            // In the 28 dp slot left of the credits pill, which starts 16 dp from the edge.
            map.uiSettings.setAttributionMargins((18 * density).toInt(), 0, 0, attributionBottomPx)
            map.uiSettings.setAttributionTintColor(attributionTint)
        }
    }

    // Skin switch: the camera is untouched, overlays and grid are redrawn (C1, J2).
    LaunchedEffect(styleJson) {
        mapView.getMapAsync { map ->
            runCatching {
                map.setStyle(Style.Builder().fromJson(styleJson)) { style ->
                    runCatching {
                        drawOverlays(style, currentOverlays.value)
                        drawGrid(map, style, currentGrid.value)
                    }.onFailure(onError)
                }
            }.onFailure(onError)
        }
    }
    val pinDrop = remember { PinDropAnimator() }
    DisposableEffect(Unit) { onDispose { pinDrop.cancel() } }
    LaunchedEffect(overlays) {
        mapView.getMapAsync { map ->
            map.style?.let { s ->
                runCatching {
                    drawOverlays(s, overlays)
                    pinDrop.onOverlays(s, overlays, animate)
                }.onFailure(onError)
            }
        }
    }
    LaunchedEffect(showGrid) {
        mapView.getMapAsync { map -> map.style?.let { s -> drawGrid(map, s, showGrid) } }
    }
    // 3D shows a tilted camera; 2D is flat and tilt gestures are off. A skin switch keeps the
    // centre and zoom (FEAT-SKINNED-MAP §3); only the 2D/3D button also zooms in (ZoomAtLeast).
    val previousTilted = remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(tilted) {
        mapView.getMapAsync { map ->
            map.uiSettings.isTiltGesturesEnabled = tilted
            val toggled = previousTilted.value != null && previousTilted.value != tilted
            previousTilted.value = tilted
            val cam = map.cameraPosition
            val target = CameraPosition.Builder(cam)
            if (tilted && toggled) {
                target.tilt(TILT_3D)
            } else if (!tilted) {
                target.tilt(0.0)
            } else {
                return@getMapAsync
            }
            move(map, CameraUpdateFactory.newCameraPosition(target.build()), animate, 500)
        }
    }
    LaunchedEffect(camera?.id) {
        val request = camera ?: return@LaunchedEffect
        mapView.getMapAsync { map ->
            val top = (topPaddingDp * density).toDouble()
            val bottom = bottomPaddingPx.toDouble()
            val side = (16 * density).toDouble()
            when (request) {
                is CameraRequest.Center -> {
                    val cam = map.cameraPosition
                    val position = CameraPosition.Builder(cam)
                        .target(LatLng(request.lat, request.lon))
                        .zoom(max(cam.zoom, request.minZoom))
                        .padding(side, top, side, bottom)
                        .build()
                    move(map, CameraUpdateFactory.newCameraPosition(position), animate, 600)
                }
                is CameraRequest.Follow -> {
                    val cam = map.cameraPosition
                    val position = CameraPosition.Builder(cam)
                        .target(LatLng(request.lat, request.lon))
                        .bearing(request.bearing)
                        .tilt(if (tilted) TILT_3D else 0.0)
                        .zoom(max(cam.zoom, request.minZoom))
                        .padding(side, top, side, bottom)
                        .build()
                    move(map, CameraUpdateFactory.newCameraPosition(position), animate, 600)
                }
                is CameraRequest.Fit -> fitPoints(map, mapView.height, request, top, bottom, density, animate)
                is CameraRequest.ZoomAtLeast -> {
                    val cam = map.cameraPosition
                    if (cam.zoom < request.zoom) move(map, CameraUpdateFactory.zoomTo(request.zoom), animate, 500)
                }
                is CameraRequest.North -> {
                    val builder = CameraPosition.Builder(map.cameraPosition).bearing(0.0)
                    if (!tilted) builder.tilt(0.0)
                    move(map, CameraUpdateFactory.newCameraPosition(builder.build()), animate, 300)
                }
                // Handled below, as the bottom slot settles.
                is CameraRequest.Reveal -> Unit
            }
        }
    }
    RevealAboveSlot(mapView, camera as? CameraRequest.Reveal, topPaddingDp, bottomPaddingPx, animate)
    FitAboveChrome(mapView, camera as? CameraRequest.Fit, topPaddingDp, bottomPaddingPx, animate)
}

/** How long a [CameraRequest.Fit] with `settle` follows the chrome's size. */
internal const val FIT_SETTLE_WINDOW_MS = 5_000L

private fun fitPoints(map: MapLibreMap, mapHeight: Int, request: CameraRequest.Fit, top: Double, bottom: Double, density: Float, animate: Boolean) {
    if (request.points.size < 2) return
    val bounds = LatLngBounds.Builder().apply { request.points.forEach { include(LatLng(it.first, it.second)) } }.build()
    val pad = (64 * density).toInt()
    val update = CameraUpdateFactory.newLatLngBounds(bounds, pad, (top + pad).toInt(), pad, (max(bottom, request.reserveBottomPx.coerceAtMost(mapHeight / 2).toDouble()) + pad).toInt())
    move(map, update, animate, 600)
}

/**
 * Fits again when the top bar or the bottom slot changes size after a settling [CameraRequest.Fit]: the trip card and
 * the guidance banner appear after the fit is asked for, and the first fit was made without them.
 */
@Composable
private fun FitAboveChrome(mapView: MapView, request: CameraRequest.Fit?, topPaddingDp: Int, bottomPaddingPx: Int, animate: Boolean) {
    val requestedAt = remember(request?.id) { android.os.SystemClock.uptimeMillis() }
    val first = remember(request?.id) { topPaddingDp to bottomPaddingPx }
    LaunchedEffect(request?.id, topPaddingDp, bottomPaddingPx) {
        val r = request?.takeIf { it.settle } ?: return@LaunchedEffect
        if (first == (topPaddingDp to bottomPaddingPx)) return@LaunchedEffect
        if (android.os.SystemClock.uptimeMillis() - requestedAt > FIT_SETTLE_WINDOW_MS) return@LaunchedEffect
        mapView.getMapAsync { map ->
            val density = mapView.resources.displayMetrics.density
            fitPoints(map, mapView.height, r, topPaddingDp * density.toDouble(), bottomPaddingPx.toDouble(), density, animate)
        }
    }
}

/**
 * Moves the camera so [request]'s point sits above the bottom slot, if the slot covers it.
 * Keyed on the slot's height too, so a card that is still opening (or grows) is followed for
 * [REVEAL_WINDOW_MS]; a point already in view never moves the map. Reduced motion jumps.
 */
@Composable
private fun RevealAboveSlot(mapView: MapView, request: CameraRequest.Reveal?, topPaddingDp: Int, bottomPaddingPx: Int, animate: Boolean) {
    val requestedAt = remember(request?.id) { android.os.SystemClock.uptimeMillis() }
    LaunchedEffect(request?.id, bottomPaddingPx) {
        val r = request ?: return@LaunchedEffect
        if (android.os.SystemClock.uptimeMillis() - requestedAt > REVEAL_WINDOW_MS) return@LaunchedEffect
        mapView.getMapAsync { map ->
            val density = mapView.resources.displayMetrics.density
            val top = topPaddingDp * density
            val bottom = bottomPaddingPx.toFloat()
            val side = 16 * density
            // The pin's ring and its label below it.
            val margin = 40 * density
            val p = map.projection.toScreenLocation(LatLng(r.lat, r.lon))
            val hidden = p.y > mapView.height - bottom - margin || p.y < top + margin || p.x < side || p.x > mapView.width - side
            val tooFar = r.minZoom != null && map.cameraPosition.zoom < r.minZoom
            if (!hidden && !tooFar) return@getMapAsync
            val position = CameraPosition.Builder(map.cameraPosition)
                .target(LatLng(r.lat, r.lon))
                .zoom(max(map.cameraPosition.zoom, r.minZoom ?: 0.0))
                .padding(side.toDouble(), top.toDouble(), side.toDouble(), bottom.toDouble())
                .build()
            move(map, CameraUpdateFactory.newCameraPosition(position), animate, 400)
        }
    }
}

/** Reduced motion jumps instead of flying (STD-ACCESSIBILITY rule 4). */
private fun move(map: MapLibreMap, update: org.maplibre.android.camera.CameraUpdate, animate: Boolean, ms: Int) {
    if (animate) map.easeCamera(update, ms) else map.moveCamera(update)
}

private const val TILT_3D = 55.0

internal const val OVERLAY_SOURCE = "kairos-overlays"

private val Ink = "#0E1A24"
private val Amber = "#FFB547"
private val Teal = "#14A3AD"

private fun kind(k: Overlay.Kind) =
    org.maplibre.android.style.expressions.Expression.eq(org.maplibre.android.style.expressions.Expression.get("kind"), k.name)

/** The overlay kinds drawn as point markers; the rest are lines and circles. */
private val MARKER_KINDS = setOf(Overlay.Kind.ME, Overlay.Kind.DESTINATION)

/** The bottom marker layer: the path goes below it, so numbers and "You" stay on top. */
internal const val MARKER_BASE_LAYER = "kairos-destination-edge"
internal const val PATH_SOURCE = "kairos-path"
internal const val PATH_CASING_LAYER = "kairos-path-casing"
internal const val PATH_LAYER = "kairos-path"
internal const val ROAD_PATH_LAYER = "kairos-path-road"

/** One straight [LineString] through [path] ((lat, lon) pairs) in the given order; nothing for fewer than 2 points. */
internal fun pathCollection(path: List<Pair<Double, Double>>): FeatureCollection =
    if (path.size < 2) {
        FeatureCollection.fromFeatures(emptyList())
    } else {
        FeatureCollection.fromFeature(Feature.fromGeometry(LineString.fromLngLats(path.map { Point.fromLngLat(it.second, it.first) })))
    }

/**
 * The errand path and route line (DOM-MAP v1.1.0 §4, "the multi-stop route line"; ADR-0012):
 * the points in the planned order. A fixed brand colour with an Ink casing, like the markers, so
 * it reads on every skin (UX-BRIEF §1.3 rule 5). Dashed when it is a straight line; solid when
 * [road], because it follows the roads (slice R1): two line layers on one source, one visible.
 * Its own GeoJSON source, so it never uses the skin's `boundary` source-layer (Law 12).
 */
internal fun drawPath(style: Style, path: List<Pair<Double, Double>>, road: Boolean = false) {
    val collection = pathCollection(path)
    val existing = style.getSourceAs<GeoJsonSource>(PATH_SOURCE)
    if (existing != null) {
        existing.setGeoJson(collection)
        showPathKind(style, road)
        return
    }
    style.addSource(GeoJsonSource(PATH_SOURCE, collection))
    val casing = LineLayer(PATH_CASING_LAYER, PATH_SOURCE).withProperties(
        PropertyFactory.lineColor(Ink),
        PropertyFactory.lineWidth(7f),
        PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
        PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
    )
    val line = LineLayer(PATH_LAYER, PATH_SOURCE).withProperties(
        PropertyFactory.lineColor(Amber),
        PropertyFactory.lineWidth(4f),
        PropertyFactory.lineDasharray(arrayOf(2f, 1.5f)),
        PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
    )
    val roadLine = LineLayer(ROAD_PATH_LAYER, PATH_SOURCE).withProperties(
        PropertyFactory.lineColor(Amber),
        PropertyFactory.lineWidth(4f),
        PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
        PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
    )
    for (layer in listOf(casing, line, roadLine)) {
        if (style.getLayer(MARKER_BASE_LAYER) != null) style.addLayerBelow(layer, MARKER_BASE_LAYER) else style.addLayer(layer)
    }
    showPathKind(style, road)
}

/** Shows the solid road layer or the dashed straight one, never both. */
private fun showPathKind(style: Style, road: Boolean) {
    style.getLayer(PATH_LAYER)?.setProperties(PropertyFactory.visibility(if (road) Property.NONE else Property.VISIBLE))
    style.getLayer(ROAD_PATH_LAYER)?.setProperties(PropertyFactory.visibility(if (road) Property.VISIBLE else Property.NONE))
}

/** [drawOverlays] for the instrumented tests. */
internal fun drawOverlaysForTest(style: Style, overlays: List<Overlay>) = drawOverlays(style, overlays)

/**
 * Markers, and the errand path from the [Overlay.Kind.PATH] points in list order. Redrawing
 * never moves the camera: only the user, locate-me and a trip's follow do (EVD-077).
 */
private fun drawOverlays(style: Style, overlays: List<Overlay>) {
    drawRings(style, overlays)
    val road = overlays.filter { it.kind == Overlay.Kind.ROAD_PATH }
    val line = road.ifEmpty { overlays.filter { it.kind == Overlay.Kind.PATH } }
    drawPath(style, line.map { it.lat to it.lon }, road = road.isNotEmpty())
    val features = overlays.filter { it.kind in MARKER_KINDS }.map { o ->
        Feature.fromGeometry(Point.fromLngLat(o.lon, o.lat)).also {
            it.addStringProperty("kind", o.kind.name)
            it.addStringProperty("label", o.label)
        }
    }
    val collection = FeatureCollection.fromFeatures(features)
    val existing = style.getSourceAs<GeoJsonSource>(OVERLAY_SOURCE)
    if (existing != null) {
        existing.setGeoJson(collection)
        return
    }
    style.addSource(GeoJsonSource(OVERLAY_SOURCE, collection))
    // Fixed brand colours with an Ink outline, legible on every skin (UX-BRIEF §1.3).
    // "You": a filled teal dot. Destination: an open amber ring around a dot. Both are labelled,
    // so shape and label, not colour alone, tell them apart (STD-ACCESSIBILITY rule 3).
    style.addLayer(
        CircleLayer(MARKER_BASE_LAYER, OVERLAY_SOURCE).withProperties(
            PropertyFactory.circleRadius(14f),
            PropertyFactory.circleOpacity(0f),
            PropertyFactory.circleStrokeColor(Ink),
            PropertyFactory.circleStrokeWidth(8f),
        ).withFilter(kind(Overlay.Kind.DESTINATION)),
    )
    style.addLayer(
        CircleLayer("kairos-destination", OVERLAY_SOURCE).withProperties(
            PropertyFactory.circleRadius(14f),
            PropertyFactory.circleOpacity(0f),
            PropertyFactory.circleStrokeColor(Amber),
            PropertyFactory.circleStrokeWidth(4f),
        ).withFilter(kind(Overlay.Kind.DESTINATION)),
    )
    style.addLayer(
        CircleLayer("kairos-destination-dot", OVERLAY_SOURCE).withProperties(
            PropertyFactory.circleRadius(5f),
            PropertyFactory.circleColor(Amber),
            PropertyFactory.circleStrokeColor(Ink),
            PropertyFactory.circleStrokeWidth(1.5f),
        ).withFilter(kind(Overlay.Kind.DESTINATION)),
    )
    style.addLayer(
        CircleLayer("kairos-me-edge", OVERLAY_SOURCE).withProperties(
            PropertyFactory.circleRadius(13f),
            PropertyFactory.circleColor(Ink),
        ).withFilter(kind(Overlay.Kind.ME)),
    )
    style.addLayer(
        CircleLayer("kairos-me", OVERLAY_SOURCE).withProperties(
            PropertyFactory.circleRadius(9f),
            PropertyFactory.circleColor(Teal),
            PropertyFactory.circleStrokeColor("#FFFFFF"),
            PropertyFactory.circleStrokeWidth(3f),
        ).withFilter(kind(Overlay.Kind.ME)),
    )
    style.addLayer(
        SymbolLayer("kairos-overlay-labels", OVERLAY_SOURCE).withProperties(
            PropertyFactory.textField(org.maplibre.android.style.expressions.Expression.get("label")),
            PropertyFactory.textFont(arrayOf("NotoSans-Regular")),
            PropertyFactory.textSize(13f),
            PropertyFactory.textOffset(arrayOf(0f, 2.0f)),
            PropertyFactory.textColor(Ink),
            PropertyFactory.textHaloColor("#FFFFFF"),
            PropertyFactory.textHaloWidth(2.2f),
            PropertyFactory.textAllowOverlap(true),
        ),
    )
}

private const val GRID_SOURCE = "kairos-grid"

/** The tactical skin's live grid: about eight lines across the view, at a round spacing. */
private fun drawGrid(map: MapLibreMap, style: Style, show: Boolean) {
    val existing = style.getSourceAs<GeoJsonSource>(GRID_SOURCE)
    if (!show) {
        existing?.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
        return
    }
    val bounds = map.projection.visibleRegion.latLngBounds
    val span = max(bounds.latitudeSpan, bounds.longitudeSpan).coerceAtLeast(1e-6)
    val step = 2.0.pow(floor(ln(span / 8) / ln(2.0)))
    val lines = mutableListOf<Feature>()
    var lon = floor(bounds.longitudeWest / step) * step
    while (lon <= bounds.longitudeEast && lines.size < 60) {
        lines += Feature.fromGeometry(LineString.fromLngLats(listOf(Point.fromLngLat(lon, bounds.latitudeSouth), Point.fromLngLat(lon, bounds.latitudeNorth))))
        lon += step
    }
    var lat = floor(bounds.latitudeSouth / step) * step
    while (lat <= bounds.latitudeNorth && lines.size < 120) {
        lines += Feature.fromGeometry(LineString.fromLngLats(listOf(Point.fromLngLat(bounds.longitudeWest, lat), Point.fromLngLat(bounds.longitudeEast, lat))))
        lat += step
    }
    val collection = FeatureCollection.fromFeatures(lines)
    if (existing != null) {
        existing.setGeoJson(collection)
        return
    }
    style.addSource(GeoJsonSource(GRID_SOURCE, collection))
    val below = if (style.getLayer("place-label") != null) "place-label" else null
    val layer = LineLayer("kairos-grid", GRID_SOURCE).withProperties(
        PropertyFactory.lineColor("#2A2A22"),
        PropertyFactory.lineOpacity(0.35f),
        PropertyFactory.lineWidth(1f),
    )
    if (below != null) style.addLayerBelow(layer, below) else style.addLayer(layer)
}

/** Rough device class for the 2D fallback until spike S1 measures real thresholds. */
object DeviceClass {
    fun prefers2D(context: Context): Boolean {
        val am = context.getSystemService(android.app.ActivityManager::class.java)
        return am?.isLowRamDevice == true || (am?.memoryClass ?: 256) < 192
    }
}
