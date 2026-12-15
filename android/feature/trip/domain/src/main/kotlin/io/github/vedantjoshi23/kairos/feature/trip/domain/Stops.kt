package io.github.vedantjoshi23.kairos.feature.trip.domain

import io.github.vedantjoshi23.kairos.core.kernel.AlarmId
import io.github.vedantjoshi23.kairos.core.kernel.LatLng

/** A stop of an errand trip (DOM-TRIP v1.2.0; FEAT-ERRAND-TRIP). Device-only (Law 5). */
@JvmInline
value class StopId(val value: String)

@JvmInline
value class ItemId(val value: String)

/**
 * FEAT-ERRAND-TRIP §3: `pending` → `arrived` → `done`, or `removed`. Arrived and done are
 * display states: they never arm, fire or silence anything (Invariant 14).
 */
enum class StopState { PENDING, ARRIVED, DONE, REMOVED }

/** One checklist entry ("x, y at A"). Device-only; never in DP storage (Invariant 17). */
data class ChecklistItem(val id: ItemId, val text: String, val checked: Boolean = false) {
    override fun toString(): String = "ChecklistItem(id=${id.value}, checked=$checked)"
}

/**
 * A destination with its own alarms (ADR-0011 point 1). [alarms] fire on the straight-line
 * distance to [position] and on nothing else. Times are monotonic elapsed milliseconds.
 * The name, note and items are user text, so [toString] hides them (STD-CODE rule 5).
 */
data class Stop(
    val id: StopId,
    val name: String,
    val position: LatLng,
    val alarms: List<Alarm>,
    val note: String? = null,
    val items: List<ChecklistItem> = emptyList(),
    val state: StopState = StopState.PENDING,
    val arrivedAtElapsedMs: Long? = null,
    val doneAtElapsedMs: Long? = null,
    /**
     * R17's mode default for this stop (DISC-DATA-MODEL v1.5.0): captured at arming and only
     * ever raised by a mid-trip mode change (R29; DOM-TRIP Invariant 18). Null means "the
     * trip's mode at arming"; a session fills it in.
     */
    val arrivalDefaultM: Double? = null,
) {
    val hasActiveAlarm: Boolean get() = alarms.any { it.state.isActive }
    val hasArmedAlarm: Boolean get() = alarms.any { it.state == AlarmState.ARMED }
    val uncheckedItems: List<ChecklistItem> get() = items.filter { !it.checked }
    val isLive: Boolean get() = state != StopState.REMOVED

    override fun toString(): String =
        "Stop(id=${id.value}, state=$state, alarms=${alarms.map { it.state }}, items=${items.size}, note=${if (note == null) "none" else "set"})"
}

/** What the user asked for in one alarm, before it is armed. */
data class AlarmPlan(
    val id: AlarmId,
    val radiusM: Double,
    val content: AlarmContent = AlarmContent(),
    /** [AlarmTriggerMode.PENDING_ARRIVAL] only when the user chose "Arm anyway" in the R4 dialog for this alarm. */
    val triggerMode: AlarmTriggerMode = AlarmTriggerMode.RADIUS,
)

/**
 * One armed alarm of a stop as the user's edit leaves it (UX-15; [TripSession.editAlarms]): an
 * existing alarm keeps its [id] and takes the new [radiusM]; an id the stop doesn't hold adds an
 * alarm with [content]. [triggerMode] is [AlarmTriggerMode.PENDING_ARRIVAL] only when the user chose
 * "Arm anyway" for an alarm armed inside its radius (R4); it applies to a new alarm or a changed radius.
 */
data class AlarmEdit(
    val id: AlarmId,
    val radiusM: Double,
    val triggerMode: AlarmTriggerMode = AlarmTriggerMode.RADIUS,
    val content: AlarmContent = AlarmContent(),
)

/** One stop of a plan (FEAT-ERRAND-TRIP §4 `TripPlan`). The text is normalised on arming. */
data class StopPlan(
    val id: StopId,
    val name: String?,
    val position: LatLng,
    val alarms: List<AlarmPlan>,
    val note: String? = null,
    val items: List<ChecklistItem> = emptyList(),
) {
    override fun toString(): String = "StopPlan(id=${id.value}, alarms=${alarms.size}, items=${items.size})"
}

/** The editable text of a stop (FEAT-ERRAND-TRIP §3, "Stop fields"). */
data class StopDetails(val name: String?, val note: String?, val items: List<ChecklistItem>) {
    override fun toString(): String = "StopDetails(items=${items.size})"
}

/** The limits of FEAT-ERRAND-TRIP §3, and how stop text is normalised. */
object StopRules {
    const val MAX_STOPS = 10
    const val MIN_ALARMS = 1
    const val MAX_ALARMS = 3
    const val NAME_MAX = 60
    const val NOTE_MAX = 500
    const val MAX_ITEMS = 30
    const val ITEM_MAX = 80

    /** The name is required: a blank one becomes "Stop N", where N is the 1-based position. */
    fun name(raw: String?, position: Int): String = raw?.trim()?.take(NAME_MAX)?.ifBlank { null } ?: "Stop $position"

    /** The note is optional: blank means none. */
    fun note(raw: String?): String? = raw?.trim()?.take(NOTE_MAX)?.ifBlank { null }

    /** Item text is trimmed and capped; blank items are dropped. At most [MAX_ITEMS]. */
    fun items(raw: List<ChecklistItem>): List<ChecklistItem> {
        val kept = raw.map { it.copy(text = it.text.trim().take(ITEM_MAX)) }.filter { it.text.isNotEmpty() }
        require(kept.size <= MAX_ITEMS) { "at most $MAX_ITEMS items per stop" }
        require(kept.map { it.id }.toSet().size == kept.size) { "duplicate item id" }
        return kept
    }
}
