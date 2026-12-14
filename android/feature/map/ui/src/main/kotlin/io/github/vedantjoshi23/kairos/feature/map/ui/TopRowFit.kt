package io.github.vedantjoshi23.kairos.feature.map.ui

/**
 * How the top row fits (owner request 2026-12-14, after the layout rework): the map style pill
 * sits between the search bar and Settings, and the search bar gives way to it. When the row is
 * too narrow, or the font too large, for both to read, the pill moves to a second row under the
 * search bar instead of losing its name.
 */
object TopRowFit {
    /** Below this row width (dp) the pill takes its own row. */
    const val STACK_BELOW_DP = 320f

    /** From this font scale the pill takes its own row. */
    const val STACK_FROM_FONT_SCALE = 1.5f

    /** The pill is never narrower than this (dp), so it always reads as a pill, not a button. */
    const val PILL_MIN_DP = 104f

    fun stacked(rowWidthDp: Float, fontScale: Float): Boolean = rowWidthDp < STACK_BELOW_DP || fontScale >= STACK_FROM_FONT_SCALE

    /** In the row the pill takes at most 45% of it (and 220 dp); on its own row, 70%. */
    fun pillMaxDp(rowWidthDp: Float, stacked: Boolean): Float =
        if (stacked) maxOf(PILL_MIN_DP, rowWidthDp * 0.7f) else maxOf(PILL_MIN_DP, minOf(rowWidthDp * 0.45f, 220f))
}
