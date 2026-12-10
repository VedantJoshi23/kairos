package io.github.vedantjoshi23.kairos.core.config

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first

/**
 * Last-known-good endpoints in a Preferences DataStore (ADR-0006). The app opens it in CE
 * storage and reaches it only lazily, never from Application.onCreate or the boot path
 * (STD-CODE rule 3; ARCH-SYSTEM §1). A stored value that does not decode reads as none.
 */
class DataStoreLastKnownGood(private val dataStore: DataStore<Preferences>) : LastKnownGoodStore {
    override suspend fun read(): BootstrapConfig? = dataStore.data.first()[KEY]?.let(BootstrapCodec::decode)

    override suspend fun write(config: BootstrapConfig) {
        dataStore.edit { it[KEY] = BootstrapCodec.encode(config) }
    }

    companion object {
        val KEY = stringPreferencesKey("last_known_good")
    }
}
