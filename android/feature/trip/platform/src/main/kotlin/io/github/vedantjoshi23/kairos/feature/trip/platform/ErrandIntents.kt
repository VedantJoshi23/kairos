package io.github.vedantjoshi23.kairos.feature.trip.platform

import android.content.Context
import android.content.Intent
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopDetails
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopPlan
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService.Companion.ACTION_ADD_STOP
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService.Companion.ACTION_EDIT_ALARMS
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService.Companion.ACTION_EDIT_STOP
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService.Companion.ACTION_REMOVE_STOP
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService.Companion.ACTION_REORDER
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService.Companion.ACTION_START_PLAN
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService.Companion.ACTION_STOP_DONE
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService.Companion.ACTION_TICK
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService.Companion.EXTRA_ALARM_IDS
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService.Companion.EXTRA_CHECKED
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService.Companion.EXTRA_DETAILS
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService.Companion.EXTRA_ITEM
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService.Companion.EXTRA_MODE
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService.Companion.EXTRA_ORDER
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService.Companion.EXTRA_RADII
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService.Companion.EXTRA_STOP
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService.Companion.EXTRA_STOPS
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService.Companion.EXTRA_TRIGGER_MODES
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.serviceIntent

/**
 * The trip service's errand actions (FEAT-ERRAND-TRIP §4): `arm(plan)` and the stop edits
 * during a trip. Starting a plan is a foreground user action, like any trip start (R5); the
 * edits act on the running trip only, and do nothing without one.
 */
object ErrandIntents {
    /** Arms [stops], in the user's order of visit, with [mode] for the whole trip (R22). */
    fun startPlan(context: Context, mode: TravelMode, stops: List<StopPlan>): Intent =
        PlanExtras.put(context.serviceIntent(ACTION_START_PLAN).putExtra(EXTRA_MODE, mode.name), EXTRA_STOPS, stops)

    /** Adds a stop to the running trip; its alarms are armed at once. */
    fun addStop(context: Context, stop: StopPlan): Intent = PlanExtras.put(context.serviceIntent(ACTION_ADD_STOP), EXTRA_STOPS, listOf(stop))

    /** Changes a stop's name, note and checklist; its alarms are unchanged. */
    fun editStop(context: Context, stopId: String, details: StopDetails): Intent =
        context.serviceIntent(ACTION_EDIT_STOP).putExtra(EXTRA_STOP, stopId).putExtra(EXTRA_DETAILS, PlanExtras.details(details))

    /** Removes a stop and turns its alarms off; the UI has asked first when one was active. */
    fun removeStop(context: Context, stopId: String): Intent = context.serviceIntent(ACTION_REMOVE_STOP).putExtra(EXTRA_STOP, stopId)

    /** The new order of visit, listing every live stop once. It never changes what fires (Invariant 14). */
    fun reorder(context: Context, stopIds: List<String>): Intent = context.serviceIntent(ACTION_REORDER).putExtra(EXTRA_ORDER, stopIds.toTypedArray())

    fun tick(context: Context, stopId: String, itemId: String, checked: Boolean): Intent =
        context.serviceIntent(ACTION_TICK).putExtra(EXTRA_STOP, stopId).putExtra(EXTRA_ITEM, itemId).putExtra(EXTRA_CHECKED, checked)

    /** "Done here": dismisses the stop's alarms; the UI has asked first when one was active. */
    fun stopDone(context: Context, stopId: String): Intent = context.serviceIntent(ACTION_STOP_DONE).putExtra(EXTRA_STOP, stopId)

    /**
     * The stop's whole armed-alarm list after an edit: parallel [alarmIds], [radiiM] and
     * [triggerModes] (the names of `AlarmTriggerMode`). An id the stop does not hold adds an
     * alarm; an armed alarm left out is removed. The session refuses a bad list whole.
     */
    fun editAlarms(context: Context, stopId: String, alarmIds: List<String>, radiiM: List<Double>, triggerModes: List<String>): Intent =
        context.serviceIntent(ACTION_EDIT_ALARMS).putExtra(EXTRA_STOP, stopId)
            .putExtra(EXTRA_ALARM_IDS, alarmIds.toTypedArray()).putExtra(EXTRA_RADII, radiiM.toDoubleArray())
            .putExtra(EXTRA_TRIGGER_MODES, triggerModes.toTypedArray())
}
