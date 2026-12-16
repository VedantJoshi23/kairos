package io.github.vedantjoshi23.kairos.feature.routing.domain

import kotlin.math.roundToInt

/** The words guidance shows and says that are the app's own (the maneuver text is the gateway's). English, metric (KC-076). */
object GuidanceText {
    const val RAIL = "Rail: no road route or turn-by-turn."
    const val OFFLINE_START = "Guidance needs a connection to start. Your alarms are still armed."
    const val OFFLINE_DRIVING = "No reroute while offline"
    const val STOPPED = "Guidance stopped"
    const val PAUSED_START = "Reroute paused. Guidance can't start right now. Your alarms are still armed."
    const val ARRIVED_DISTANCE = "Arrived"

    /** Mid-sentence use of a provider's instruction ("Then turn left"): its first letter is lowercased. */
    fun lowerFirst(instruction: String): String = instruction.replaceFirstChar { it.lowercaseChar() }

    fun arriving(label: String): String = "Arriving at $label"

    fun noRoad(label: String): String = "No road route to $label"

    /** "Reroute paused. Follow the line or head to Grocer A (1.2 km straight-line)". */
    fun reroutePaused(label: String?, straightM: Double?): String {
        val head = if (label == null) "head to the next stop" else "head to $label"
        val far = straightM?.let { " (${distance(it)} straight-line)" }.orEmpty()
        return "Reroute paused. Follow the line or $head$far"
    }

    /** "35 m", "350 m", "1.2 km", "24 km": rounded so the headline does not flicker with every fix. */
    fun distance(m: Double): String = when {
        m < NEAR_M -> "${(m / 10).roundToInt() * 10} m"
        m < KM_M -> "${(m / 50).roundToInt() * 50} m"
        m < TEN_KM_M -> "%.1f km".format(java.util.Locale.US, m / KM_M)
        else -> "${(m / KM_M).roundToInt()} km"
    }

    private const val NEAR_M = 100.0
    private const val KM_M = 1000.0
    private const val TEN_KM_M = 10_000.0
}
