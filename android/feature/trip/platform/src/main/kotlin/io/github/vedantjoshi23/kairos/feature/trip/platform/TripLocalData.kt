package io.github.vedantjoshi23.kairos.feature.trip.platform

import android.content.Context
import io.github.vedantjoshi23.kairos.feature.trip.data.TripErasure

/**
 * BC1's data as local erasure sees it, for app/ (Law 6; FEAT-LOCAL-ERASURE). Storage stays inside
 * BC1. Each call returns true only when the part is confirmed empty, and none can touch an armed
 * trip (Law 1).
 */
object TripLocalData {
    /** A trip is running, or armed and waiting to resume after a restart. */
    suspend fun armed(context: Context): Boolean = TripService.active.value || TripErasure.tripArmed(context)

    suspend fun deleteEndedTrips(context: Context): Boolean = TripErasure.deleteEndedTrips(context)

    suspend fun clearSummary(context: Context): Boolean = TripErasure.clearSummary(context)

    suspend fun clearBootRecord(context: Context): Boolean = TripErasure.clearBootRecord(context)

    suspend fun resetSettings(context: Context): Boolean = TripErasure.resetSettings(context)
}
