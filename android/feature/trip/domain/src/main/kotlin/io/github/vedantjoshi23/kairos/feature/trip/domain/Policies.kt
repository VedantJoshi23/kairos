package io.github.vedantjoshi23.kairos.feature.trip.domain

import kotlin.math.max
import kotlin.math.min

/** Radius rules (FEAT-ARRIVAL-ALARM §3; KC-079: the user sets the distance). */
object RadiusPolicy {
    const val MIN_M = 200.0
    const val MAX_M = 50_000.0

    fun isValid(radiusM: Double): Boolean = radiusM in MIN_M..MAX_M

    /**
     * An editable suggestion scaled to trip length. It never exceeds half the trip,
     * so a fresh suggestion does not land the user inside the radius (R4).
     */
    fun suggest(tripDistanceM: Double, mode: TravelMode): Double {
        val (lo, hi) = suggestionRangeM(mode)
        val scaled = (tripDistanceM * 0.1).coerceIn(lo, hi)
        return max(MIN_M, min(scaled, tripDistanceM * 0.5))
    }

    /**
     * The first alarm's starting distance. With the trip distance known it is [suggest]; before the first
     * fix it is the low end of the mode's band (never a hidden 10 km, R22), or [MIN_M] while no mode is
     * chosen. The arm form swaps it for the trip-scaled value once the distance is known, if untouched.
     */
    fun initialFor(tripDistanceM: Double?, mode: TravelMode?): Double = when {
        mode == null -> MIN_M
        tripDistanceM == null -> suggestionRangeM(mode).first
        else -> suggest(tripDistanceM, mode)
    }

    /** The band a suggestion is scaled into, per mode (also shown in the mode hint, FEAT-COMMUTE-MODE §3). */
    fun suggestionRangeM(mode: TravelMode): Pair<Double, Double> = when (mode) {
        TravelMode.WALK -> 200.0 to 1_000.0
        TravelMode.CYCLE -> 500.0 to 3_000.0
        TravelMode.ROAD, TravelMode.RAIL -> 2_000.0 to 10_000.0
    }
}

/** R17: arrival = min(mode default, smallest active radius). */
object ArrivalPolicy {
    fun arrivalDistanceM(mode: TravelMode, alarms: List<Alarm>): Double = arrivalDistanceM(mode.arrivalDefaultM, alarms)

    /** R17 with a stop's own default, which a mid-trip mode change may have raised (R29). */
    fun arrivalDistanceM(defaultM: Double, alarms: List<Alarm>): Double {
        val smallest = alarms.filter { it.state.isActive }.minOfOrNull { it.radiusM }
        return if (smallest == null) defaultM else min(defaultM, smallest)
    }

    /** The same rule for radii that are not armed yet (the arm form and the R4 dialog). */
    fun forRadii(mode: TravelMode, radiiM: List<Double>): Double {
        val smallest = radiiM.minOrNull()
        return if (smallest == null) mode.arrivalDefaultM else min(mode.arrivalDefaultM, smallest)
    }

    /** R4: radii the user is already inside when arming; the UI must ask before arming these. */
    fun radiiAlreadyInside(currentDistanceM: Double, radiiM: List<Double>): List<Double> =
        radiiM.filter { currentDistanceM <= it }

    /**
     * R4 "Arm anyway": each alarm the user is already inside is armed [AlarmTriggerMode.PENDING_ARRIVAL],
     * to be confirmed by a qualifying fix; every other alarm stays [AlarmTriggerMode.RADIUS], so
     * none fires later than its radius (Law 2).
     * With no known distance nothing is inside, and every alarm is a radius alarm.
     */
    fun triggerModesForArmAnyway(currentDistanceM: Double?, radiiM: List<Double>): List<AlarmTriggerMode> =
        radiiM.map { if (currentDistanceM != null && currentDistanceM <= it) AlarmTriggerMode.PENDING_ARRIVAL else AlarmTriggerMode.RADIUS }
}

/** How an armed alarm's trigger is evaluated per fix (R4, R17; DIV-009 option (a)). */
object TriggerPolicy {
    /** A confirming fix is at most this old, on elapsed realtime. */
    const val CONFIRM_MAX_AGE_MS = 30_000L

    /** The accuracy bound's floor. */
    const val CONFIRM_MIN_ACCURACY_M = 100.0

    /** A pending R4 alarm no fix has confirmed or reverted within this long of arming becomes RADIUS. */
    const val PENDING_TIMEOUT_MS = 120_000L

    /** The worst accuracy a confirming fix may have: max(100 m, 10% of the radius). */
    fun confirmAccuracyM(radiusM: Double): Double = max(CONFIRM_MIN_ACCURACY_M, REVERT_RADIUS_SHARE * radiusM)

    /**
     * Whether [fix], at [distanceM] from the stop, confirms a pending R4 alarm of [radiusM]: it is at
     * most 30 s old at [nowElapsedMs], its accuracy is within [confirmAccuracyM], and the whole
     * accuracy circle lies inside the radius (distance + accuracy <= radius).
     */
    fun confirms(fix: Fix, distanceM: Double, radiusM: Double, nowElapsedMs: Long): Boolean =
        nowElapsedMs - fix.elapsedMs in 0..CONFIRM_MAX_AGE_MS &&
            fix.accuracyM <= confirmAccuracyM(radiusM) &&
            distanceM + fix.accuracyM <= radiusM

    /** The revert margin's floor: GPS jitter at the radius's edge must not revert an R4 alarm. */
    const val REVERT_MIN_MARGIN_M = 200.0

    /** The revert margin's share of the radius. */
    const val REVERT_RADIUS_SHARE = 0.10

    /** The distance beyond the radius at which an ARRIVAL alarm becomes a RADIUS alarm for good. */
    fun revertMarginM(radiusM: Double): Double = max(REVERT_RADIUS_SHARE * radiusM, REVERT_MIN_MARGIN_M)

    /**
     * The mode a pending R4 alarm takes at the first fix after arming (the owner-proxy ruling on
     * DIV-009's stale-fix edge, revised): ARRIVAL for a confirming fix ([confirms]) within
     * [PENDING_TIMEOUT_MS] of [pendingSinceMs]; RADIUS for any other fix, evaluated as RADIUS on
     * that same fix, so a stale, inaccurate or near-edge fix inside the radius rings at once. The
     * first fix always resolves it: an R4 alarm is never later than a RADIUS alarm of the same
     * radius unless a qualifying fix confirmed it. With no [nowElapsedMs] (no clock) nothing
     * confirms, and the timeout is measured to the fix's own time.
     */
    fun resolvePending(alarm: Alarm, fix: Fix, distanceM: Double, nowElapsedMs: Long?, pendingSinceMs: Long): AlarmTriggerMode = when {
        alarm.triggerMode != AlarmTriggerMode.PENDING_ARRIVAL -> alarm.triggerMode
        timedOut(pendingSinceMs, nowElapsedMs ?: fix.elapsedMs) -> AlarmTriggerMode.RADIUS
        nowElapsedMs != null && confirms(fix, distanceM, alarm.radiusM, nowElapsedMs) -> AlarmTriggerMode.ARRIVAL
        else -> AlarmTriggerMode.RADIUS
    }

    /** Whether a pending R4 alarm armed at [pendingSinceMs] has reached its 120 s timeout at [nowElapsedMs]. */
    fun timedOut(pendingSinceMs: Long, nowElapsedMs: Long): Boolean = nowElapsedMs - pendingSinceMs >= PENDING_TIMEOUT_MS

    /** A fix this far out puts the user clearly outside [alarm]'s radius: it reverts to RADIUS. */
    fun revertsToRadius(alarm: Alarm, distanceM: Double): Boolean =
        alarm.triggerMode == AlarmTriggerMode.ARRIVAL && distanceM > alarm.radiusM + revertMarginM(alarm.radiusM)

    /**
     * The distance at or under which [alarm] fires: its radius, or for an ARRIVAL alarm its stop's
     * current arrival distance [stopArrivalM] (R17, as raised by Invariant 18). R17 never exceeds
     * the smallest active radius at the stop, so an ARRIVAL alarm never fires outside its radius.
     */
    fun triggerDistanceM(alarm: Alarm, stopArrivalM: Double): Double = when (alarm.triggerMode) {
        // A fix always resolves a pending alarm first (see [TripSession.onFix]); R3 treats it as a radius alarm.
        AlarmTriggerMode.RADIUS, AlarmTriggerMode.PENDING_ARRIVAL -> alarm.radiusM
        AlarmTriggerMode.ARRIVAL -> stopArrivalM
    }
}

enum class PreflightItem {
    DISCLOSURE,
    LOCATION_PERMISSION,
    SYSTEM_LOCATION,
    FIX_SOURCE,
    PRECISION,
    NOTIFICATIONS,
    ALARM_VOLUME,
    FULL_SCREEN_INTENT,

    /** R26 extended by R28: a chosen tone can't be opened; the bundled tone will ring instead. */
    ALARM_TONE,
}

enum class Severity { BLOCK, WARN }

/** [alarmNames] names the alarms an [PreflightItem.ALARM_TONE] finding is about. */
data class PreflightFinding(
    val item: PreflightItem,
    val severity: Severity,
    val alarmNames: List<String> = emptyList(),
    /** The alarm-stream level an [PreflightItem.ALARM_VOLUME] finding is about, so the text can name it (DIV-026). */
    val volume: AlarmVolume? = null,
)

/** The alarm stream's [level] out of its [max] (as read from the AudioManager). */
data class AlarmVolume(val level: Int, val max: Int) {
    val muted: Boolean get() = level <= 0

    /** Muted, or below a quarter of the maximum (FEAT-ARRIVAL-ALARM v1.2.1 section 3). A warning, never a block. */
    val low: Boolean get() = muted || level * LOW_FRACTION_DENOMINATOR < max

    private companion object {
        const val LOW_FRACTION_DENOMINATOR = 4
    }
}

data class PreflightInput(
    val disclosureRecorded: Boolean,
    val locationPermissionGranted: Boolean,
    val systemLocationOn: Boolean,
    val fixSourceAvailable: Boolean,
    val preciseGranted: Boolean,
    val reportedAccuracyM: Double?,
    val notificationsGranted: Boolean,
    /** The alarm stream's level and maximum; a warning when muted or under a quarter (never a block). */
    val alarmVolume: Int,
    val alarmVolumeMax: Int,
    val fullScreenIntentAvailable: Boolean,
    val smallestRadiusM: Double,
    /** Names of the alarms whose chosen tone could not be opened (R28 pre-flight tone check). */
    val unplayableToneAlarms: List<String> = emptyList(),
)

/**
 * R26: re-checked on every Start trip. Each failing item either blocks the start or
 * degrades with a warning. A warning is allowed only where a guaranteed alert channel
 * remains (Laws 1 and 14).
 */
object Preflight {
    /** Approximate location on Android 12+ is about 1–3 km; assume the worst when unreported. */
    const val APPROXIMATE_ACCURACY_FALLBACK_M = 3_000.0

    fun check(input: PreflightInput): List<PreflightFinding> = buildList {
        if (!input.disclosureRecorded) add(PreflightFinding(PreflightItem.DISCLOSURE, Severity.BLOCK))
        if (!input.locationPermissionGranted) add(PreflightFinding(PreflightItem.LOCATION_PERMISSION, Severity.BLOCK))
        if (!input.systemLocationOn) add(PreflightFinding(PreflightItem.SYSTEM_LOCATION, Severity.BLOCK))
        if (!input.fixSourceAvailable) add(PreflightFinding(PreflightItem.FIX_SOURCE, Severity.BLOCK))
        if (!input.preciseGranted) {
            val accuracy = input.reportedAccuracyM ?: APPROXIMATE_ACCURACY_FALLBACK_M
            val severity = if (input.smallestRadiusM < accuracy) Severity.BLOCK else Severity.WARN
            add(PreflightFinding(PreflightItem.PRECISION, severity))
        }
        if (!input.notificationsGranted) add(PreflightFinding(PreflightItem.NOTIFICATIONS, Severity.BLOCK))
        val volume = AlarmVolume(input.alarmVolume, input.alarmVolumeMax)
        if (volume.low) add(PreflightFinding(PreflightItem.ALARM_VOLUME, Severity.WARN, volume = volume))
        if (!input.fullScreenIntentAvailable) add(PreflightFinding(PreflightItem.FULL_SCREEN_INTENT, Severity.WARN))
        // Never a block: the bundled fallback tone rings instead (R28; DOM-TRIP Invariant 16).
        if (input.unplayableToneAlarms.isNotEmpty()) {
            add(PreflightFinding(PreflightItem.ALARM_TONE, Severity.WARN, input.unplayableToneAlarms))
        }
    }

    fun canStart(findings: List<PreflightFinding>): Boolean = findings.none { it.severity == Severity.BLOCK }

    /**
     * The pre-flight rerun after a mid-trip mode change (FEAT-COMMUTE-MODE §3; K1): advisory
     * only. Every finding becomes a warning shown on the trip card, because nothing found
     * mid-trip may disarm, pause or end a running trip (Law 1).
     */
    fun midTrip(findings: List<PreflightFinding>): List<PreflightFinding> = findings.map { it.copy(severity = Severity.WARN) }
}
