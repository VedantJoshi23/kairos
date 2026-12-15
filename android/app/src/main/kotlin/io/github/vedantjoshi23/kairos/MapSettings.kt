package io.github.vedantjoshi23.kairos

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.vedantjoshi23.kairos.core.designsystem.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settings by preferencesDataStore(name = "settings")

/** Settings fields owned by BC3, stored in Jetpack DataStore (ADR-0006; DISC-DATA-MODEL Settings). */
class MapSettings(private val context: Context) {
    private val skinKey = stringPreferencesKey("default_skin")
    private val flatKey = booleanPreferencesKey("flat_maps")
    private val themeKey = stringPreferencesKey("theme")
    private val reduceMotionKey = booleanPreferencesKey("reduce_motion")
    private val welcomeSeenKey = booleanPreferencesKey("welcome_seen")
    private val pinHintDoneKey = booleanPreferencesKey("pin_hint_done")
    private val approxChipDismissedKey = booleanPreferencesKey("approx_chip_dismissed")

    fun skin(default: String): Flow<String> = context.settings.data.map { it[skinKey] ?: default }
    fun flat(default: Boolean): Flow<Boolean> = context.settings.data.map { it[flatKey] ?: default }
    val theme: Flow<ThemeMode> = context.settings.data.map { p -> p[themeKey]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM }
    val reduceMotion: Flow<Boolean> = context.settings.data.map { it[reduceMotionKey] ?: false }
    val welcomeSeen: Flow<Boolean> = context.settings.data.map { it[welcomeSeenKey] ?: false }
    val pinHintDone: Flow<Boolean> = context.settings.data.map { it[pinHintDoneKey] ?: false }

    /** The "Approximate location" chip was dismissed with "Not now"; cleared when the access changes (DIV-027). */
    val approxChipDismissed: Flow<Boolean> = context.settings.data.map { it[approxChipDismissedKey] ?: false }

    suspend fun setApproxChipDismissed(dismissed: Boolean) {
        context.settings.edit { it[approxChipDismissedKey] = dismissed }
    }

    suspend fun setSkin(id: String) {
        context.settings.edit { it[skinKey] = id }
    }
    suspend fun setFlat(flat: Boolean) {
        context.settings.edit { it[flatKey] = flat }
    }
    suspend fun setTheme(mode: ThemeMode) {
        context.settings.edit { it[themeKey] = mode.name }
    }
    suspend fun setReduceMotion(on: Boolean) {
        context.settings.edit { it[reduceMotionKey] = on }
    }
    suspend fun setWelcomeSeen() {
        context.settings.edit { it[welcomeSeenKey] = true }
    }
    suspend fun setPinHintDone() {
        context.settings.edit { it[pinHintDoneKey] = true }
    }

    /** Local erasure (Law 6): every setting back to its default. True when the store is confirmed empty. */
    suspend fun reset(): Boolean {
        context.settings.edit { it.clear() }
        return context.settings.data.first().asMap().isEmpty()
    }
}
