package io.github.vedantjoshi23.kairos

import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.map.platform.Overlay
import io.github.vedantjoshi23.kairos.feature.trip.domain.DistanceFormat
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService
import io.github.vedantjoshi23.kairos.feature.trip.ui.PreviewRing

/**
 * The circles drawn on the map: the accuracy halo around "You" (P1-10) and the alarm radii
 * (UX-19). Pure, so the rules are tested without a map. Every radius is a straight-line distance
 * (Law 2), drawn as geometry, never as an administrative boundary (Law 12); nothing here is logged (Law 8).
 */
object MapCircles {
    /** While a form is open the circles are strong; during a trip they are quiet (UX-BRIEF §3.2). */
    const val FORM_ALPHA = 0.7f
    const val TRIP_ALPHA = 0.4f

    /** The halo and the alarm circles together, in the order they are drawn. */
    fun all(me: LatLng?, accuracyM: Double?, previews: List<PreviewRing>, running: TripService.Companion.Status?): List<Overlay> =
        halo(me, accuracyM) + radii(previews, running)

    /** The soft circle of the last fix's accuracy around "You"; none without a fix or an accuracy. */
    fun halo(me: LatLng?, accuracyM: Double?): List<Overlay> =
        if (me != null && accuracyM != null && accuracyM > 0.0) {
            listOf(Overlay("me-accuracy", Overlay.Kind.ACCURACY, me.lat, me.lon, "", radiusM = accuracyM))
        } else {
            emptyList()
        }

    /**
     * Alarm circles: the form's [previews] while one is open (the arm form and the edit form report
     * every ring they show), otherwise the armed alarms of the running trip, each stop's around itself.
     */
    fun radii(previews: List<PreviewRing>, running: TripService.Companion.Status?): List<Overlay> = when {
        previews.isNotEmpty() -> ringsOf(previews, FORM_ALPHA)
        running != null -> ringsOf(running.stops.map { PreviewRing(it.lat, it.lon, it.armedRadiiM) }, TRIP_ALPHA)
        else -> emptyList()
    }

    private fun ringsOf(rings: List<PreviewRing>, alpha: Float): List<Overlay> = rings.flatMapIndexed { s, ring ->
        ring.radiiM.mapIndexed { i, r ->
            Overlay("radius-$s-$i", Overlay.Kind.RADIUS, ring.lat, ring.lon, "${i + 1} · ${DistanceFormat.radius(r)}", radiusM = r, alpha = alpha)
        }
    }
}
