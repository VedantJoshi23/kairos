package io.github.vedantjoshi23.kairos.feature.map.domain

/**
 * Whether a trip's follow-fit has to move the camera (DIV-032, UX-BRIEF §3.5). The camera stays where it is while
 * every point is inside the padded visible area and the frame is not more than [SLACK_ZOOM] levels wider than the
 * fit the points would get; a point outside, or a frame that is too wide, moves it.
 */
object FitNeed {
    const val SLACK_ZOOM = 1.0

    fun needed(allInside: Boolean, currentZoom: Double, targetZoom: Double): Boolean =
        !allInside || currentZoom < targetZoom - SLACK_ZOOM
}
