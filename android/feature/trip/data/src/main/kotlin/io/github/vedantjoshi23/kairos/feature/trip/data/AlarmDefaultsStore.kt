package io.github.vedantjoshi23.kairos.feature.trip.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmDefaults
import io.github.vedantjoshi23.kairos.feature.trip.domain.ToneRef
import io.github.vedantjoshi23.kairos.feature.trip.domain.VibrationPatternId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.alarmDefaults by preferencesDataStore(name = "alarm_defaults")

/**
 * Settings › Alarms: the default tone and vibration for new alarms (DISC-DATA-MODEL Settings
 * alarmDefaultTone and alarmDefaultVibration; device-only, CE storage, after unlock).
 * An unreadable store reads as "no defaults", which rings the bundled tone (R28).
 */
object AlarmDefaultsStore {
    private val toneKey = stringPreferencesKey("alarm_default_tone")
    private val vibrationKey = stringPreferencesKey("alarm_default_vibration")

    fun flow(context: Context): Flow<AlarmDefaults> = context.applicationContext.alarmDefaults.data
        .map { p -> AlarmDefaults(ToneRef.parse(p[toneKey]), VibrationPatternId.parse(p[vibrationKey])) }
        .catch { emit(AlarmDefaults()) }

    suspend fun set(context: Context, defaults: AlarmDefaults) {
        context.applicationContext.alarmDefaults.edit { p ->
            val tone = defaults.tone?.takeUnless { it is ToneRef.System && it.isSilent }
            if (tone == null) p.remove(toneKey) else p[toneKey] = tone.encoded
            p[vibrationKey] = defaults.vibration.name
        }
    }

    /** Local erasure (Law 6): back to "no defaults". True when the store is confirmed empty. */
    suspend fun reset(context: Context): Boolean {
        val store = context.applicationContext.alarmDefaults
        store.edit { it.clear() }
        return store.data.first().asMap().isEmpty()
    }
}
