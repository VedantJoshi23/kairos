package io.github.vedantjoshi23.kairos.feature.trip.platform

import android.content.Context
import android.content.Intent
import io.github.vedantjoshi23.kairos.core.kernel.AlarmId
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmEdit
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopId
import io.github.vedantjoshi23.kairos.feature.trip.domain.TripSession
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService.Companion.ACTION_EDIT_ALARMS
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService.Companion.EXTRA_ALARM_IDS
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService.Companion.EXTRA_ALARM_STOPS
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService.Companion.EXTRA_RADII
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService.Companion.EXTRA_REQUEST
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService.Companion.EXTRA_TRIGGER_MODES
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.serviceIntent

/**
 * The outcome of one "Edit alarms" save, kept in the trip's status until the next edit (DIV-025 item 2).
 * The app shows "Alarms not changed" from it, so the answer survives an activity recreation. [stopIds]
 * are the stops the save named. Ids only: never positions or distances (Law 8).
 */
data class AlarmEditResult(val requestId: String, val accepted: Boolean, val stopIds: List<String>) {
    override fun toString(): String = "AlarmEditResult(accepted=$accepted, stops=${stopIds.size})"
}

/** One stop's armed-alarm list in a save: parallel ids, radii and trigger modes (names of `AlarmTriggerMode`). */
data class AlarmEditPart(val stopId: String, val alarmIds: List<String>, val radiiM: List<Double>, val triggerModes: List<String>) {
    override fun toString(): String = "AlarmEditPart(alarms=${alarmIds.size})" // distances are the user's data: never logged
}

/**
 * The "Edit alarms" intent and how the service applies it (UX-15; FEAT-ARRIVAL-ALARM section 3). One intent
 * carries every changed stop, so the session applies the whole save or none of it. The extras are flat,
 * one entry per alarm: its stop, id, radius and trigger mode.
 */
object AlarmEditRequest {
    fun intent(context: Context, requestId: String, parts: List<AlarmEditPart>): Intent {
        val flat = parts.flatMap { p -> p.alarmIds.indices.map { i -> Triple(p.stopId, p.alarmIds[i], p.radiiM[i] to p.triggerModes.getOrNull(i)) } }
        return context.serviceIntent(ACTION_EDIT_ALARMS)
            .putExtra(EXTRA_REQUEST, requestId)
            .putExtra(EXTRA_ALARM_STOPS, flat.map { it.first }.toTypedArray())
            .putExtra(EXTRA_ALARM_IDS, flat.map { it.second }.toTypedArray())
            .putExtra(EXTRA_RADII, flat.map { it.third.first }.toDoubleArray())
            .putExtra(EXTRA_TRIGGER_MODES, flat.map { it.third.second.orEmpty() }.toTypedArray())
    }

    /** Each stop's edits in the order sent, or null when the intent is malformed (arrays of different lengths, none). */
    internal fun parse(intent: Intent): List<Pair<StopId, List<AlarmEdit>>>? {
        val (stops, ids, radii) = arrays(intent) ?: return null
        val edits = ids.indices.map { i -> stops[i] to AlarmEdit(AlarmId(ids[i]), radii[i], TripService.triggerModeExtra(intent, i)) }
        return edits.groupBy({ it.first }, { it.second }).map { (stop, list) -> StopId(stop) to list }
    }

    /** The stop, id and radius arrays when present, non-empty and of one length; else null. */
    private fun arrays(intent: Intent): Triple<Array<String>, Array<String>, DoubleArray>? {
        val stops = intent.getStringArrayExtra(EXTRA_ALARM_STOPS)
        val ids = intent.getStringArrayExtra(EXTRA_ALARM_IDS)
        val radii = intent.getDoubleArrayExtra(EXTRA_RADII)
        return if (stops != null && ids != null && radii != null) sameLength(stops, ids, radii) else null
    }

    private fun sameLength(stops: Array<String>, ids: Array<String>, radii: DoubleArray): Triple<Array<String>, Array<String>, DoubleArray>? =
        if (stops.isNotEmpty() && stops.size == ids.size && ids.size == radii.size) Triple(stops, ids, radii) else null

    /**
     * Applies [intent] to [session]. Null when it has no request id (nothing to report; a valid save is still
     * applied). Otherwise the result: accepted, or refused whole for a malformed list or any refusal of the
     * session, which leaves the trip as it was (Law 1). It never throws and never alerts.
     */
    internal fun run(session: TripSession, intent: Intent, nowElapsedMs: Long): AlarmEditResult? {
        val requestId = intent.getStringExtra(EXTRA_REQUEST)
        val changes = parse(intent)
        val stopIds = intent.getStringArrayExtra(EXTRA_ALARM_STOPS)?.distinct().orEmpty()
        val accepted = changes != null && apply(session, changes, nowElapsedMs)
        return requestId?.let { AlarmEditResult(it, accepted, stopIds) }
    }

    private fun apply(session: TripSession, changes: List<Pair<StopId, List<AlarmEdit>>>, nowElapsedMs: Long): Boolean = try {
        session.editAlarms(changes, nowElapsedMs)
        true
    } catch (e: IllegalArgumentException) {
        android.util.Log.w("KairosTrip", "alarm edit refused: ${e.message}")
        false
    }
}
