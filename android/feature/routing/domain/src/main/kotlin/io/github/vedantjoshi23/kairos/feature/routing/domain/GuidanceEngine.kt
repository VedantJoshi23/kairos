package io.github.vedantjoshi23.kairos.feature.routing.domain

import io.github.vedantjoshi23.kairos.core.kernel.Geo
import io.github.vedantjoshi23.kairos.core.kernel.LatLng

/**
 * Where the user is on the route at one fix. [offRoute] is this fix alone: the controller waits
 * for a second in a row before it asks for a reroute (a confirmed signal, FEAT-TURN-BY-TURN §3).
 */
data class GuidanceFrame(
    val leg: Int,
    val stepIndex: Int,
    val alongM: Double,
    val remainingStepM: Double,
    val remainingLegM: Double,
    val arrived: Boolean,
    val offRoute: Boolean,
    val headingDeg: Double,
    val snapped: LatLng,
)

/**
 * Follows one [GuidanceRoute]: which step and leg the user is on, how far to the next maneuver
 * and to the stop, whether the leg is done and whether the user has left the route. Pure, on the
 * device, reading nothing but the fixes it is given. It owns no alarm logic and nothing here can
 * reach one (Law 2).
 */
class GuidanceEngine(val route: GuidanceRoute) {
    private val points = ArrayList<LatLng>()
    private val stepStartIdx = IntArray(route.steps.size)
    private val line: RouteLine
    private val stepStartM: DoubleArray
    private val stepEndM: DoubleArray
    private var lastAlongM = 0.0

    /** The leg being followed; moves on with [advanceLeg] or by itself once the user is well past the stop. */
    var leg: Int = 0
        private set

    /** The whole route, to draw. */
    val path: List<LatLng> get() = points

    init {
        route.steps.forEachIndexed { i, step ->
            val first = step.points.firstOrNull()
            val joined = first != null && points.isNotEmpty() && Geo.distanceMeters(points.last(), first) < JOIN_M
            stepStartIdx[i] = if (joined || step.points.isEmpty()) maxOf(0, points.size - 1) else points.size
            points += if (joined) step.points.drop(1) else step.points
        }
        line = RouteLine(points)
        stepStartM = DoubleArray(route.steps.size) { line.cumulativeM.getOrElse(stepStartIdx[it]) { 0.0 } }
        stepEndM = DoubleArray(route.steps.size) { i -> if (i + 1 < route.steps.size) stepStartM[i + 1] else line.lengthM }
    }

    /** The legs the route covers. */
    val legCount: Int get() = route.legCount

    fun advanceLeg(): Boolean = (leg < legCount - 1).also { if (it) leg++ }

    /** Moves to [target] (never backwards, never past the last leg). */
    fun alignLeg(target: Int) {
        leg = maxOf(leg, target.coerceIn(0, maxOf(0, legCount - 1)))
    }

    private fun stepsOfLeg(l: Int): IntRange {
        val first = route.steps.indexOfFirst { it.leg == l }
        val last = route.steps.indexOfLast { it.leg == l }
        return if (first < 0) IntRange.EMPTY else first..last
    }

    private fun legEndM(l: Int): Double = stepsOfLeg(l).lastOrNull()?.let { stepEndM[it] } ?: line.lengthM

    /** The frame for a user standing at the start of the current leg (before any fix). */
    fun initial(): GuidanceFrame {
        val range = stepsOfLeg(leg)
        val idx = range.firstOrNull() ?: 0
        val start = line.points.firstOrNull() ?: LatLng(0.0, 0.0)
        return GuidanceFrame(leg, idx, stepStartM.getOrElse(idx) { 0.0 }, stepEndM.getOrElse(idx) { 0.0 } - stepStartM.getOrElse(idx) { 0.0 }, legEndM(leg) - stepStartM.getOrElse(idx) { 0.0 }, false, false, 0.0, start)
    }

    fun update(position: LatLng, accuracyM: Double): GuidanceFrame {
        val limit = maxOf(OFF_ROUTE_M, accuracyM)
        var snap = line.snap(position, lastAlongM - BACKTRACK_M)
        if (snap.offM > limit) {
            val whole = line.snap(position)
            if (whole.offM < snap.offM) snap = whole
        }
        val onRoute = snap.offM <= limit
        if (onRoute) lastAlongM = snap.alongM
        // Well past the stop with another leg to go: the user has moved on (they did not stop).
        if (onRoute && snap.alongM > legEndM(leg) + MOVED_ON_M) advanceLeg()
        val range = stepsOfLeg(leg)
        val idx = range.lastOrNull { stepStartM[it] <= snap.alongM } ?: range.firstOrNull() ?: 0
        val remainingLeg = maxOf(0.0, legEndM(leg) - snap.alongM)
        return GuidanceFrame(
            leg = leg,
            stepIndex = idx,
            alongM = snap.alongM,
            remainingStepM = maxOf(0.0, stepEndM.getOrElse(idx) { 0.0 } - snap.alongM),
            remainingLegM = remainingLeg,
            arrived = onRoute && remainingLeg <= ARRIVAL_M,
            offRoute = !onRoute && accuracyM <= MAX_RELIABLE_ACCURACY_M,
            headingDeg = snap.bearingDeg,
            snapped = snap.point,
        )
    }

    companion object {
        /** Further than this from the line (or the fix's own accuracy, if worse) is off the route. */
        const val OFF_ROUTE_M = 50.0

        /** A fix this poor never decides the user left the route. */
        const val MAX_RELIABLE_ACCURACY_M = 100.0

        /** The user is at the stop when this close to the end of the leg. */
        const val ARRIVAL_M = 30.0

        private const val MOVED_ON_M = 100.0
        private const val BACKTRACK_M = 150.0
        private const val JOIN_M = 1.0
    }
}
