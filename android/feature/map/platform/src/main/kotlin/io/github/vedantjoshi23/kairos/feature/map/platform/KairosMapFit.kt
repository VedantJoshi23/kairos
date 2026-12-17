package io.github.vedantjoshi23.kairos.feature.map.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import io.github.vedantjoshi23.kairos.feature.map.domain.FitInsets
import io.github.vedantjoshi23.kairos.feature.map.domain.FitNeed
import io.github.vedantjoshi23.kairos.feature.map.domain.FitPadding
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView

/** How long a [CameraRequest.Fit] with `settle` follows the chrome's size. */
internal const val FIT_SETTLE_WINDOW_MS = 5_000L

@Suppress("LongParameterList")
internal fun fitPoints(map: MapLibreMap, mapHeight: Int, request: CameraRequest.Fit, top: Double, bottom: Double, density: Float, animate: Boolean, mapWidth: Int) {
    if (request.points.size < 2) return
    val bounds = LatLngBounds.Builder().apply { request.points.forEach { include(LatLng(it.first, it.second)) } }.build()
    // Proportional to the visible area, with a minimum box (bug 16), not a fixed 64 dp on a wide, short screen.
    val pad = FitPadding.compute(mapWidth, mapHeight, top, bottom, request.reserveBottomPx, density)
    val target = map.getCameraForLatLngBounds(bounds, intArrayOf(pad.left, pad.top, pad.right, pad.bottom))
    val zoom = target?.let { t -> request.maxZoom?.let { minOf(t.zoom, it) } ?: t.zoom }
    val skip = request.onlyIfNeeded && zoom != null && !FitNeed.needed(allInside(map, request, pad, mapWidth, mapHeight), map.cameraPosition.zoom, zoom)
    if (skip) return
    val update = if (target != null && zoom != null) {
        CameraUpdateFactory.newCameraPosition(CameraPosition.Builder(target).zoom(zoom).build())
    } else {
        CameraUpdateFactory.newLatLngBounds(bounds, pad.left, pad.top, pad.right, pad.bottom)
    }
    move(map, update, animate, 600)
}

private fun allInside(map: MapLibreMap, request: CameraRequest.Fit, pad: FitInsets, width: Int, height: Int): Boolean {
    val projection = map.projection
    return request.points.all {
        val p = projection.toScreenLocation(LatLng(it.first, it.second))
        p.x >= pad.left && p.x <= width - pad.right && p.y >= pad.top && p.y <= height - pad.bottom
    }
}

/**
 * Fits again when the top bar or the bottom slot changes size after a settling [CameraRequest.Fit]: the trip card and
 * the guidance banner appear after the fit is asked for, and the first fit was made without them.
 */
@Composable
internal fun FitAboveChrome(mapView: MapView, request: CameraRequest.Fit?, topPaddingDp: Int, bottomPaddingPx: Int, animate: Boolean) {
    val requestedAt = remember(request?.id) { android.os.SystemClock.uptimeMillis() }
    val first = remember(request?.id) { topPaddingDp to bottomPaddingPx }
    LaunchedEffect(request?.id, topPaddingDp, bottomPaddingPx) {
        val r = request?.takeIf { it.settle } ?: return@LaunchedEffect
        if (first == (topPaddingDp to bottomPaddingPx)) return@LaunchedEffect
        if (android.os.SystemClock.uptimeMillis() - requestedAt > FIT_SETTLE_WINDOW_MS) return@LaunchedEffect
        mapView.getMapAsync { map ->
            val density = mapView.resources.displayMetrics.density
            fitPoints(map, mapView.height, r, topPaddingDp * density.toDouble(), bottomPaddingPx.toDouble(), density, animate, mapView.width)
        }
    }
}
