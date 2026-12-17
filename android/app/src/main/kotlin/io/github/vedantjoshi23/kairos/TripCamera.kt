package io.github.vedantjoshi23.kairos

import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.map.platform.CameraRequest

/**
 * The camera during a trip (DIV-032, UX-BRIEF §3.5): the guidance camera when guidance follows a route, else a
 * follow-fit of "You" and the next stop that moves only when needed, else "You" alone. [force] (a trip's start, the
 * locate button) always frames both.
 */
object TripCamera {
    const val FIT_MAX_ZOOM = 16.0
    const val CENTER_MIN_ZOOM = 13.0

    fun request(you: LatLng, nextStop: LatLng?, guidance: CameraRequest?, force: Boolean): CameraRequest =
        guidance ?: nextStop?.let { fit(you, it, force, settle = false) } ?: CameraRequest.Center(you.lat, you.lon, CENTER_MIN_ZOOM)

    /** "You" and the next stop in view; [force] clears `onlyIfNeeded`. */
    fun fit(you: LatLng, stop: LatLng, force: Boolean, settle: Boolean): CameraRequest.Fit =
        CameraRequest.Fit(listOf(you.lat to you.lon, stop.lat to stop.lon), settle = settle, maxZoom = FIT_MAX_ZOOM, onlyIfNeeded = !force)
}

/** Starting guidance during a trip hands the camera back to the guidance follow; otherwise [following] stands (T5). */
fun followAfterGuidance(running: Boolean, tripActive: Boolean, following: Boolean): Boolean = if (running && tripActive) true else following

/** The stop the trip widget names: the first of the trip's path stops, or null with no trip. */
fun nextStopOf(trip: io.github.vedantjoshi23.kairos.feature.trip.platform.TripService.Companion.Status?): LatLng? =
    trip?.let { activeTripPathStops(it).firstOrNull()?.position }
