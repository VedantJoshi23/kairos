package io.github.vedantjoshi23.kairos.feature.trip.domain

import java.util.Locale
import kotlin.math.roundToInt

/**
 * The commute mode's names and its one-line hints (FEAT-COMMUTE-MODE §3; R22). Pure text over
 * the policies: the numbers come from RadiusPolicy, ArrivalPolicy and TravelMode.maxSpeedMps,
 * and no hint ever states a time or an ETA (Law 2).
 */
object ModeHints {
    /** "Walk", "Cycle", "Road", "Rail": chip, button and menu labels. */
    fun label(mode: TravelMode): String = when (mode) {
        TravelMode.WALK -> "Walk"
        TravelMode.CYCLE -> "Cycle"
        TravelMode.ROAD -> "Road"
        TravelMode.RAIL -> "Rail"
    }

    /** The stored `commuteMode` setting; anything unknown reads as "never chosen" (no hidden default). */
    fun parse(stored: String?): TravelMode? = TravelMode.entries.firstOrNull { it.name == stored }

    /** TalkBack for the mode button (FEAT-COMMUTE-MODE §3). */
    fun buttonDescription(mode: TravelMode?): String =
        if (mode == null) "Travel mode: not chosen. Double-tap to choose." else "Travel mode: ${label(mode)}. Double-tap to change."

    /** Under the radius: why this suggestion, e.g. "Suggested 8 km for rail: trains cover ground fast and stations are spread out." */
    fun radius(mode: TravelMode, suggestionM: Double?): String {
        val reason = when (mode) {
            TravelMode.RAIL -> "trains cover ground fast and stations are spread out"
            TravelMode.ROAD -> "buses and cars cover ground fast"
            TravelMode.CYCLE, TravelMode.WALK -> RadiusPolicy.suggestionRangeM(mode).let { (lo, hi) -> "suggestions stay within ${km(lo)}–${km(hi)} km" }
        }
        val lead = if (suggestionM == null) "For ${noun(mode)}" else "Suggested ${DistanceFormat.radius(suggestionM)} for ${noun(mode)}"
        return "$lead: $reason."
    }

    /** R17 in words, with the value ArrivalPolicy would use for these radii. */
    fun arrival(mode: TravelMode, radiiM: List<Double>): String {
        val within = DistanceFormat.radius(ArrivalPolicy.forRadii(mode, radiiM))
        return when (mode) {
            TravelMode.RAIL, TravelMode.ROAD -> "Counts as arrived within $within on rail and road, because stops are rarely at the exact pin."
            TravelMode.WALK, TravelMode.CYCLE -> "Counts as arrived within $within walking or cycling."
        }
    }

    /** R3 in words: the speed Kairos assumes while GPS is lost. */
    fun locationLoss(mode: TravelMode): String {
        val how = when (mode) {
            TravelMode.RAIL -> "by rail"
            TravelMode.ROAD -> "by road"
            TravelMode.CYCLE -> "by bike"
            TravelMode.WALK -> "on foot"
        }
        return "If GPS drops (tunnels), Kairos assumes you could be moving up to ${maxSpeedKmh(mode)} km/h $how and warns you early."
    }

    /** TravelMode.maxSpeedMps in whole km/h: Rail 180, Road 130, Cycle 32, Walk 9. */
    fun maxSpeedKmh(mode: TravelMode): Int = (mode.maxSpeedMps * 3.6).roundToInt()

    private fun noun(mode: TravelMode): String = when (mode) {
        TravelMode.RAIL -> "rail"
        TravelMode.ROAD -> "road"
        TravelMode.CYCLE -> "cycling"
        TravelMode.WALK -> "walking"
    }

    private fun km(m: Double): String = String.format(Locale.US, "%.1f", m / 1_000.0).trimEnd('0').trimEnd('.')
}
