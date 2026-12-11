package io.github.vedantjoshi23.kairos.feature.trip.domain

/**
 * The trip card's alarm line for a one-destination trip (UX-BRIEF §3.6). Pure, so every
 * branch is a JVM test. It only describes the alarms; it never changes when one rings.
 */
object TripCardText {
    /**
     * [armedRadiiM]: the alarms still waiting. [snoozed]: alarms snoozed now, which ring again
     * (Invariant 12). [ringsNearM]: set when an armed alarm was armed inside its radius ("Arm
     * anyway", R4), so it rings at the arrival distance (R17), not at its radius.
     */
    fun nextAlarm(distanceM: Double?, armedRadiiM: List<Double>, snoozed: Int = 0, ringsNearM: Double? = null): String {
        val next = armedRadiiM.maxOrNull()
        val insideNext = next != null && (distanceM == null || distanceM <= next)
        val line = when {
            // QA: after "Arm anyway" the card said "Next alarm at 1 km" while inside 1 km.
            ringsNearM != null && insideNext -> "Rings near the stop (about ${DistanceFormat.radius(ringsNearM)})"
            // QA: after a snooze the card said "All alarms have rung".
            next == null && snoozed > 0 -> return if (snoozed == 1) "Snoozed · rings again soon" else "$snoozed alarms snoozed · they ring again soon"
            next == null -> "All alarms have rung"
            distanceM != null && distanceM > next -> "Next alarm at ${DistanceFormat.radius(next)} · rings in about ${DistanceFormat.remaining(distanceM - next)}"
            else -> "Next alarm at ${DistanceFormat.radius(next)}"
        }
        return if (snoozed > 0) "$line · $snoozed snoozed" else line
    }
}
