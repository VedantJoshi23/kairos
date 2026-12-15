package io.github.vedantjoshi23.kairos.feature.map.domain

import io.github.vedantjoshi23.kairos.core.kernel.Geo
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * A circle of a given radius on the sphere, as points for a GeoJSON ring (UX-19 radius preview,
 * P1-10 accuracy halo). It is geometry only, a straight-line radius (Law 2), never an
 * administrative boundary (Law 12), and it holds no stored position.
 */
object GeoCircle {
    /** Points around a ring: enough that 50 km still reads as a circle. */
    const val STEPS = 72

    /** Shortest and longest radius drawn: a hair of a circle is invisible and a huge one wraps the globe. */
    const val MIN_RADIUS_M = 1.0
    const val MAX_RADIUS_M = 1_000_000.0

    /**
     * The ring as (lat, lon) pairs, starting due north and going clockwise, closed (the last
     * point equals the first). The radius is clamped to [MIN_RADIUS_M]..[MAX_RADIUS_M].
     */
    fun ring(lat: Double, lon: Double, radiusM: Double, steps: Int = STEPS): List<Pair<Double, Double>> {
        val d = radiusM.coerceIn(MIN_RADIUS_M, MAX_RADIUS_M) / Geo.EARTH_RADIUS_M
        val phi1 = Math.toRadians(lat)
        val lambda1 = Math.toRadians(lon)
        val points = (0 until steps).map { k ->
            val bearing = 2 * Math.PI * k / steps
            val phi2 = asin(sin(phi1) * cos(d) + cos(phi1) * sin(d) * cos(bearing))
            val lambda2 = lambda1 + atan2(sin(bearing) * sin(d) * cos(phi1), cos(d) - sin(phi1) * sin(phi2))
            Math.toDegrees(phi2).coerceIn(-90.0, 90.0) to normaliseLon(Math.toDegrees(lambda2))
        }
        return points + points.first()
    }

    /** The ring's northernmost point: where a label sits. */
    fun north(lat: Double, lon: Double, radiusM: Double): Pair<Double, Double> = ring(lat, lon, radiusM, steps = 4).first()

    private fun normaliseLon(deg: Double): Double = ((deg + 540.0) % 360.0) - 180.0
}
