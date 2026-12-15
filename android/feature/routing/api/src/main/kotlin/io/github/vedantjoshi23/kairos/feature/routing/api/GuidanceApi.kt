package io.github.vedantjoshi23.kairos.feature.routing.api

import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import kotlinx.coroutines.flow.StateFlow

/**
 * One stop of a guided trip: where it is and the name guidance speaks and shows ("Arriving at
 * Grocer A"). The label never leaves the device: only the positions are sent (Law 5; ADR-0013).
 */
data class GuidanceStop(val position: LatLng, val label: String) {
    override fun toString(): String = "GuidanceStop(redacted)"
}

/** Where guidance is: nothing, asking for a route, following one, at the leg's stop, or unable to. */
enum class GuidancePhase { OFF, STARTING, GUIDING, ARRIVED, FAILED }

/** The spoken guidance: on, muted by the user, or the phone has no English voice data. */
enum class VoiceStatus { ON, MUTED, UNAVAILABLE }

/**
 * The arrow on the banner: [turnDegrees] clockwise from straight ahead (0 straight, 90 right,
 * -90 left, 180 a U-turn), or the arrival mark when [arrival].
 */
data class ManeuverIcon(val turnDegrees: Int, val arrival: Boolean = false)

/**
 * The next maneuver (FEAT-TURN-BY-TURN §3). [distanceText] is the headline ("350 m"). [announcement]
 * is what TalkBack announces once for this maneuver: it never holds the distance, which changes
 * with every fix.
 */
data class GuidanceBanner(
    val distanceText: String,
    val primary: String,
    val secondary: String?,
    val then: String?,
    val icon: ManeuverIcon,
    /** True while more stops follow the one the leg ends at, so "Next stop" is offered. */
    val canSkipStop: Boolean,
) {
    val announcement: String get() = listOfNotNull(primary, secondary).joinToString(". ")
}

/**
 * Everything the app shows of guidance. [line] is the whole route to draw; [headingDeg] is the
 * route's direction at the user, for the follow camera. Display only: nothing here feeds, delays
 * or dismisses an alarm (Law 2; DOM-ROUTING Invariant 1). Positions never print (LatLng redacts).
 */
data class GuidanceState(
    val phase: GuidancePhase = GuidancePhase.OFF,
    val banner: GuidanceBanner? = null,
    /** One line under the banner: "Reroute paused…", "No reroute while offline", "No road route to X", or why guidance could not start. */
    val notice: String? = null,
    val voice: VoiceStatus = VoiceStatus.ON,
    val line: List<LatLng> = emptyList(),
    val position: LatLng? = null,
    val headingDeg: Float? = null,
    val attribution: String? = null,
    val attributionUrl: String? = null,
    val fixTheMapUrl: String? = null,
    /** After "Guidance stopped": the user may restart it (STD-CODE rule 5). */
    val canRestart: Boolean = false,
) {
    /** Guidance is on its way, on, or at a stop. */
    val running: Boolean get() = phase == GuidancePhase.STARTING || phase == GuidancePhase.GUIDING || phase == GuidancePhase.ARRIVED
}

/**
 * Turn-by-turn guidance for the current leg of a running trip (FEAT-TURN-BY-TURN; ADR-0013).
 * Guidance is a guide, not an alarm: nothing here reaches the trip engine, and an alarm that
 * rings silences the voice at once ([setAlarmRinging]). Rail is never guided and sends nothing
 * (FEAT-TURN-BY-TURN v0.2.0). Every call returns at once; the work runs off the caller's thread.
 */
interface GuidanceApi {
    val guidance: StateFlow<GuidanceState>

    /** Asks for a route from [origin] through [stops] in order (a user action: "Start guidance"). */
    fun startGuidance(origin: LatLng, stops: List<GuidanceStop>, mode: RouteMode)

    /** A fix from the trip's in-use location stream. Never asks for location itself (Law 3). */
    fun onFix(position: LatLng, accuracyM: Double)

    /** The stops still to visit changed (one done, removed or added). Guidance moves on, or asks again. */
    fun updateStops(stops: List<GuidanceStop>)

    /** The trip's mode changed: Rail stops guidance, another profile asks for a route again. */
    fun changeMode(mode: RouteMode)

    /** "Next stop": skip the rest of this leg. */
    fun nextStop()

    fun stopGuidance()

    fun setVoice(on: Boolean)

    /** True while any trip alert rings: speech stops at once and pending prompts are dropped. */
    fun setAlarmRinging(ringing: Boolean)
}
