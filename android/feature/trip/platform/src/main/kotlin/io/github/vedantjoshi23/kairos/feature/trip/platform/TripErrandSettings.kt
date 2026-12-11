package io.github.vedantjoshi23.kairos.feature.trip.platform

import android.content.Context
import io.github.vedantjoshi23.kairos.feature.trip.data.LockScreenStore
import io.github.vedantjoshi23.kairos.feature.trip.data.TripSummaryStore
import io.github.vedantjoshi23.kairos.feature.trip.domain.TripSummary
import kotlinx.coroutines.flow.Flow

/**
 * "Show stop details on the lock screen" for Settings › Alarms (FEAT-ERRAND-TRIP §3, §6;
 * FEAT-ALARM-CUSTOMISATION §3 "Defaults"). On by default. Storage stays inside BC1.
 */
object TripLockScreen {
    fun flow(context: Context): Flow<Boolean> = LockScreenStore.flow(context)

    suspend fun set(context: Context, show: Boolean) = LockScreenStore.set(context, show)
}

/**
 * The end-of-trip summary card for app/ (FEAT-ERRAND-TRIP §3): written when a trip ends, shown
 * until the user closes it. Reading or closing it starts nothing (Law 3).
 */
object TripSummaries {
    fun flow(context: Context): Flow<TripSummary?> = TripSummaryStore.flow(context)

    suspend fun close(context: Context) = TripSummaryStore.clear(context)
}
