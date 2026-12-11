package io.github.vedantjoshi23.kairos.feature.location.domain

import io.github.vedantjoshi23.kairos.core.kernel.Geo
import io.github.vedantjoshi23.kairos.core.kernel.LatLng

/**
 * The debug movement simulator's route (KC-176; debug builds only, never Play evidence):
 * from [start] through [stops] in their order, in straight lines at [speedMps].
 *
 * At each stop but the last it waits at least [minDwellMs], so the trip sees fixes at the
 * stop and its alarms can ring, and then for as long as `holdAt(stop index)` is true (the
 * app passes "this stop's alarm is ringing"). Once that alarm is dismissed it drives on to
 * the next stop. It stays at the last stop.
 *
 * Time comes from the caller's clock through [positionAt], so several collectors of the
 * same route share one journey rather than each moving it on.
 */
class SimulatedRoute(
    start: LatLng,
    stops: List<LatLng>,
    private val speedMps: Double,
    private val minDwellMs: Long = MIN_DWELL_MS,
) {
    private val points: List<LatLng> = listOf(start) + stops
    private val lastStop = stops.size - 1

    /** The leg being driven: from points[leg] to points[leg + 1], so towards stop [leg]. */
    private var leg = 0
    private var alongM = 0.0

    /** The stop being waited at, or null while driving. */
    private var holdingAt: Int? = null
    private var heldMs = 0L
    private var lastMs: Long? = null

    init {
        require(stops.isNotEmpty()) { "a route needs at least one stop" }
        require(speedMps > 0.0) { "the speed must be positive" }
    }

    /** The stop being driven to or waited at, as an index into the stops. */
    val currentStop: Int get() = holdingAt ?: leg

    /** True once the last stop is reached. */
    val arrived: Boolean get() = holdingAt == lastStop

    /** Where the simulated traveller is at [nowMs], moving on from the last call. */
    @Synchronized
    fun positionAt(nowMs: Long, holdAt: (Int) -> Boolean = { false }): LatLng {
        val dt = (nowMs - (lastMs ?: nowMs)).coerceAtLeast(0L)
        lastMs = nowMs
        val held = holdingAt
        if (held != null) {
            heldMs += dt
            if (held < lastStop && heldMs >= minDwellMs && !holdAt(held)) {
                holdingAt = null
                leg = held + 1
                alongM = 0.0
            }
        } else {
            drive(speedMps * dt / 1000.0)
        }
        return position()
    }

    private fun drive(metres: Double) {
        val length = Geo.distanceMeters(points[leg], points[leg + 1])
        alongM += metres
        if (alongM >= length - ARRIVED_WITHIN_M) {
            alongM = length
            holdingAt = leg
            heldMs = 0L
        }
    }

    private fun position(): LatLng {
        val held = holdingAt
        if (held != null) return points[held + 1]
        val from = points[leg]
        val to = points[leg + 1]
        val length = Geo.distanceMeters(from, to)
        val f = if (length <= 0.0) 1.0 else (alongM / length).coerceIn(0.0, 1.0)
        return LatLng(from.lat + (to.lat - from.lat) * f, from.lon + (to.lon - from.lon) * f)
    }

    companion object {
        /** The least time spent at a stop before driving on: several fixes inside every radius. */
        const val MIN_DWELL_MS = 5_000L

        /** Closer than this to a stop counts as there (rounding in the distance). */
        private const val ARRIVED_WITHIN_M = 0.5
    }
}
