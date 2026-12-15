package io.github.vedantjoshi23.kairos.feature.routing.domain

import io.github.vedantjoshi23.kairos.core.kernel.Geo
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot

/** Where a position falls on a [RouteLine]: metres along it, metres off it, the line's heading there and the nearest point. */
internal data class Snap(val alongM: Double, val offM: Double, val bearingDeg: Double, val point: LatLng)

/**
 * A route's line with distances measured along it (metres from its start). Pure geometry on
 * the device: it reads no location itself (Law 13).
 */
internal class RouteLine(val points: List<LatLng>) {
    /** [cumulativeM] has one entry per point: the distance along the line at that point. */
    val cumulativeM: DoubleArray = DoubleArray(points.size).also { c ->
        for (i in 1 until points.size) c[i] = c[i - 1] + Geo.distanceMeters(points[i - 1], points[i])
    }

    val lengthM: Double get() = cumulativeM.lastOrNull() ?: 0.0

    /**
     * The nearest point of the line to [p], looking only at the part of the line from
     * [fromAlongM] on, so a route that doubles back is not matched to its earlier half.
     */
    fun snap(p: LatLng, fromAlongM: Double = 0.0): Snap {
        var best: Snap? = null
        for (i in 0 until points.size - 1) {
            if (cumulativeM[i + 1] < fromAlongM) continue
            val candidate = snapToSegment(p, i)
            if (best == null || candidate.offM < best.offM) best = candidate
        }
        return best ?: Snap(0.0, Double.MAX_VALUE, 0.0, points.firstOrNull() ?: p)
    }

    private fun snapToSegment(p: LatLng, i: Int): Snap {
        val a = points[i]
        val b = points[i + 1]
        val kx = cos(Math.toRadians(a.lat)) * METRES_PER_DEGREE
        val bx = (b.lon - a.lon) * kx
        val by = (b.lat - a.lat) * METRES_PER_DEGREE
        val px = (p.lon - a.lon) * kx
        val py = (p.lat - a.lat) * METRES_PER_DEGREE
        val len2 = bx * bx + by * by
        val t = if (len2 == 0.0) 0.0 else ((px * bx + py * by) / len2).coerceIn(0.0, 1.0)
        val off = hypot(px - t * bx, py - t * by)
        val segment = cumulativeM[i + 1] - cumulativeM[i]
        val bearing = (Math.toDegrees(atan2(bx, by)) + FULL_TURN) % FULL_TURN
        val nearest = LatLng(a.lat + t * (b.lat - a.lat), a.lon + t * (b.lon - a.lon))
        return Snap(cumulativeM[i] + t * segment, off, bearing, nearest)
    }

    private companion object {
        const val METRES_PER_DEGREE = 111_194.93
        const val FULL_TURN = 360.0
    }
}
