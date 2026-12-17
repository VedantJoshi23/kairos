package io.github.vedantjoshi23.kairos.feature.map.domain

import kotlin.math.max
import kotlin.math.min

/** Camera-fit padding in pixels, as MapLibre's `newLatLngBounds(bounds, left, top, right, bottom)` takes it. */
data class FitInsets(val left: Int, val top: Int, val right: Int, val bottom: Int)

/**
 * The padding of a fit-to-points camera move (bug 16). The padding used to be a fixed 64 dp on every
 * side on top of the chrome, which on a wide, short viewport (a foldable's 4:3 inner screen, a tablet)
 * left a tiny box, so the fit zoomed far out and the pin and "You" nearly overlapped. Here the padding
 * is a fraction of the visible area (the map less the top bar and the bottom slot), is bounded by
 * [MIN_PAD_DP] and [MAX_PAD_DP], and shrinks first when the box that remains would be too small. The
 * chrome itself is also clamped, so the box keeps at least [MIN_BOX_FRACTION] of the height.
 */
object FitPadding {
    const val PAD_FRACTION = 0.08
    const val MIN_PAD_DP = 12.0
    const val MAX_PAD_DP = 64.0

    /** The box left for the points keeps at least this share of the map's height and width. */
    const val MIN_BOX_FRACTION = 0.4

    /** The bottom reserve (a form sheet) never takes more than this share of the height. */
    const val MAX_RESERVE_FRACTION = 0.5

    @Suppress("LongParameterList")
    fun compute(widthPx: Int, heightPx: Int, topPx: Double, bottomPx: Double, reserveBottomPx: Int, density: Float): FitInsets {
        if (widthPx <= 0 || heightPx <= 0) return FitInsets(0, 0, 0, 0)
        val h = heightPx.toDouble()
        val w = widthPx.toDouble()
        val maxChrome = h * (1.0 - MIN_BOX_FRACTION)
        val reserve = reserveBottomPx.coerceAtLeast(0).toDouble().coerceAtMost(h * MAX_RESERVE_FRACTION)
        var bottom = max(bottomPx.coerceAtLeast(0.0), reserve).coerceAtMost(maxChrome)
        val top = topPx.coerceAtLeast(0.0).coerceAtMost(maxChrome - bottom).coerceAtLeast(0.0)
        if (top + bottom > maxChrome) bottom = maxChrome - top
        val visibleH = h - top - bottom
        val minPad = MIN_PAD_DP * density
        val maxPad = MAX_PAD_DP * density
        var pad = (min(w, visibleH) * PAD_FRACTION).coerceIn(minPad, maxPad)
        // Shrink the padding, not the box, when the box would be too small to hold the points.
        pad = min(pad, (visibleH - h * MIN_BOX_FRACTION) / 2.0).coerceAtLeast(0.0)
        pad = min(pad, (w - w * MIN_BOX_FRACTION) / 2.0)
        return FitInsets(pad.toInt(), (top + pad).toInt(), pad.toInt(), (bottom + pad).toInt())
    }
}
