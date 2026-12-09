package io.github.vedantjoshi23.kairos.feature.trip.domain

import java.util.Locale
import kotlin.math.roundToLong

/**
 * Display text for distances (UX-BRIEF §3.6). Pure formatting: it never changes a value
 * that a policy uses. The app is English-only (KC-076), so the decimal mark is fixed.
 */
object DistanceFormat {
    /**
     * A live straight-line distance (Law 2): under 1 km in metres rounded to 10 ("850 m"),
     * 1-10 km with one decimal ("4.3 km"), 10 km and over in whole km ("24 km").
     */
    fun remaining(meters: Double): String {
        val m = meters.coerceAtLeast(0.0)
        val tens = (m / 10.0).roundToLong() * 10
        if (tens < 1_000) return "$tens m"
        val tenths = (m / 100.0).roundToLong() // the distance in 0.1 km
        if (tenths < 100) return String.format(Locale.US, "%.1f km", tenths / 10.0)
        return "${(m / 1_000.0).roundToLong()} km"
    }

    /**
     * An alarm distance as the user set it: under 1 km in whole metres ("800 m"), otherwise
     * km with at most two decimals and no trailing zeros ("10 km", "2.5 km", "1.25 km").
     */
    fun radius(meters: Double): String {
        val m = meters.coerceAtLeast(0.0)
        if (m.roundToLong() < 1_000) return "${m.roundToLong()} m"
        val km = String.format(Locale.US, "%.2f", m / 1_000.0).trimEnd('0').trimEnd('.')
        return "$km km"
    }
}
