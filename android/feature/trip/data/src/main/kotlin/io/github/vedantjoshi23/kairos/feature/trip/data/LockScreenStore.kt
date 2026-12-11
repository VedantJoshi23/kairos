package io.github.vedantjoshi23.kairos.feature.trip.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/**
 * Settings `showStopDetailsOnLockScreen` (FEAT-ERRAND-TRIP §6), default on. Device-only, CE
 * storage: the trip service reads it after unlock and carries it in memory to the alarm
 * screen, which itself reads no CE storage. An unreadable store reads as the default.
 */
object LockScreenStore {
    private val showKey = booleanPreferencesKey("show_stop_details_on_lock_screen")

    fun flow(context: Context): Flow<Boolean> = context.applicationContext.tripSettings.data
        .map { p -> p[showKey] ?: true }
        .catch { emit(true) }

    suspend fun set(context: Context, show: Boolean) {
        context.applicationContext.tripSettings.edit { it[showKey] = show }
    }
}
