package io.github.vedantjoshi23.kairos.feature.trip.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.vedantjoshi23.kairos.feature.trip.domain.ModeHints
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

internal val Context.tripSettings by preferencesDataStore(name = "trip_settings")

/**
 * Settings `commuteMode` (DISC-DATA-MODEL v1.5.0; FEAT-COMMUTE-MODE §6): null until the user
 * first chooses. Device-only, CE storage. An unreadable or unknown value reads as "never
 * chosen", so there is no hidden default (R22).
 */
object CommuteModeStore {
    private val modeKey = stringPreferencesKey("commute_mode")

    fun flow(context: Context): Flow<TravelMode?> = context.applicationContext.tripSettings.data
        .map { p -> ModeHints.parse(p[modeKey]) }
        .catch { emit(null) }

    suspend fun set(context: Context, mode: TravelMode) {
        context.applicationContext.tripSettings.edit { it[modeKey] = mode.name }
    }

    /** Tests only: back to "never chosen". */
    suspend fun clear(context: Context) {
        context.applicationContext.tripSettings.edit { it.remove(modeKey) }
    }
}
