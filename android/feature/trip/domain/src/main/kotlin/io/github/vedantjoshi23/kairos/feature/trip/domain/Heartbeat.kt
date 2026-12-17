package io.github.vedantjoshi23.kairos.feature.trip.domain

/** Written by the trip foreground service on its own timer (DISC-DATA-MODEL v1.3.0). */
data class Heartbeat(val atWallMs: Long, val elapsedMs: Long, val bootCount: Int?)

/**
 * The only trip data in device-protected storage: no coordinates, no history.
 * Fields map to TripBootRecord in DISC-DATA-MODEL; persisted with fixed proto numbers.
 *
 * *(v1.4.0)* [armedStopLabels] (at most [MAX_STOP_LABELS] names) and [armedStopCount] name
 * the stops of an errand that still have an active alarm. They are labels only: never
 * notes, items or alarm names (DOM-TRIP Invariant 17). A one-stop trip leaves them empty
 * and 0, so its record is exactly the single-destination record (ADR-0011 point 6), and a
 * record written before E2 reads the same way.
 *
 * *(v1.5.1)* [alarmTriggerModes] lines up with [alarmStates]: each alarm's
 * [AlarmTriggerMode] name. It is empty when every alarm is RADIUS, so such a record, and one
 * written before v1.5.1, reads as all RADIUS (DIV-009).
 */
data class TripBootRecord(
    val tripId: String,
    val armed: Boolean,
    val destinationLabel: String,
    val alarmStates: List<String>,
    val heartbeat: Heartbeat?,
    val armedStopLabels: List<String> = emptyList(),
    val armedStopCount: Int = 0,
    val alarmTriggerModes: List<String> = emptyList(),
) {
    companion object {
        const val MAX_STOP_LABELS = 5
    }
}

enum class BootVerdict {
    /** No armed trip: nothing to do. */
    NOT_ARMED,

    /** The trip service is alive. */
    FRESH,

    /** Raise R25 "Trip alarm interrupted". */
    STALE,

    /** Device restarted since the heartbeat: the boot path raises R25. */
    DIFFERENT_BOOT,
}

/**
 * The fail-safe reading of the heartbeat (DISC-DATA-MODEL v1.2.0+): when in doubt, alert.
 *
 * *(v1.5.3, DIV-030)* [serviceRunning] is whether the trip service runs in the evaluating
 * process: false or null (unknown) uses [staleThresholdMs] (90 s); true uses [wedgedThresholdMs]
 * (5 min). A missing, future-dated or different-boot heartbeat is stale in every case.
 */
object HeartbeatPolicy {
    fun evaluate(
        record: TripBootRecord?,
        nowWallMs: Long,
        nowElapsedMs: Long,
        currentBootCount: Int?,
        serviceRunning: Boolean?,
        staleThresholdMs: Long,
        wedgedThresholdMs: Long,
        futureToleranceMs: Long,
    ): BootVerdict {
        if (record == null || !record.armed) return BootVerdict.NOT_ARMED
        val hb = record.heartbeat ?: return BootVerdict.STALE
        if (currentBootCount == null || hb.bootCount == null || hb.bootCount != currentBootCount) {
            return BootVerdict.DIFFERENT_BOOT
        }
        if (hb.atWallMs > nowWallMs + futureToleranceMs) return BootVerdict.STALE
        val age = nowElapsedMs - hb.elapsedMs
        val limit = if (serviceRunning == true) wedgedThresholdMs else staleThresholdMs
        if (age < 0 || age > limit) return BootVerdict.STALE
        return BootVerdict.FRESH
    }

    fun shouldRaiseInterrupted(verdict: BootVerdict): Boolean =
        verdict == BootVerdict.STALE || verdict == BootVerdict.DIFFERENT_BOOT
}

/**
 * Whether the app offers to resume at launch (bug 14): an armed trip record while no trip service
 * runs in this process means the service died without ending the trip (a crash, a kill). The offer
 * is independent of the crash report and of the R25 notification, so reopening the app by its icon
 * always shows it. It never starts anything itself: resume is a foreground user action (R5, R25).
 * [resumable] says a resume would restore a trip (the stored trip has a live stop with an active alarm), so
 * the offer is never made for a trip that has ended (DIV-031 C3).
 */
object ResumeOffer {
    fun shouldOffer(record: TripBootRecord?, serviceRunning: Boolean, resumable: Boolean): Boolean =
        record != null && record.armed && !serviceRunning && resumable
}

/**
 * Whether the launch intent's resume extra is honoured (DIV-031 C4): only on a fresh launch, so a recreation
 * (saved state) or a relaunch from Recents never resumes a trip without a tap.
 */
object ResumeLaunch {
    fun honour(hasExtra: Boolean, restored: Boolean, fromHistory: Boolean): Boolean = hasExtra && !restored && !fromHistory
}
