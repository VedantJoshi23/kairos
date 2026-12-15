package io.github.vedantjoshi23.kairos

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStoreFile
import io.github.vedantjoshi23.kairos.core.config.BootstrapClient
import io.github.vedantjoshi23.kairos.core.config.BootstrapConfig
import io.github.vedantjoshi23.kairos.core.config.BootstrapFetcher
import io.github.vedantjoshi23.kairos.core.config.ConfigResolver
import io.github.vedantjoshi23.kairos.core.config.DataStoreLastKnownGood
import io.github.vedantjoshi23.kairos.core.config.HttpsBootstrapFetcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import java.util.concurrent.ConcurrentHashMap

/**
 * Wiring of the bootstrap-config client (FEAT-SKINNED-MAP §3; ADR-0009; STD-SECURITY rule 4).
 * Hilt provides one [BootstrapClient], reached only through dagger.Lazy (STD-CODE rule 3:
 * the last-known-good store is in CE storage), and MainActivity refreshes it in the
 * background. The alarm path never uses it.
 */
object Bootstrap {
    /**
     * The bootstrap file on the project's GitHub Pages site (ADR-0009; DISC-TECHNICAL-
     * ARCHITECTURE: the owner's `vedantjoshi23.github.io` site). This is STD-CODE rule 8's
     * sanctioned bootstrap default. Until the file is published there, the fetch fails
     * quietly and the app keeps last-known-good, then the built-in endpoints below.
     */
    const val URL = "https://vedantjoshi23.github.io/kairos/bootstrap.json"

    private const val LAST_KNOWN_GOOD_FILE = "bootstrap_last_known_good"

    /** One DataStore per file and process, as DataStore requires. */
    private val stores = ConcurrentHashMap<String, DataStore<Preferences>>()

    /** The provider gateway's host (slice 3; ADR-0009: DuckDNS with Let's Encrypt on the VM's nginx). */
    const val API_HOST = "whisperingorion.duckdns.org"

    /**
     * Built-in endpoints. The API host allowlist holds exact hostnames only (STD-SECURITY
     * rule 4): the one gateway host, never another name in the DuckDNS zone.
     */
    fun resolver(): ConfigResolver = ConfigResolver(
        builtIn = BootstrapConfig(
            apiBaseUrl = "https://$API_HOST/",
            // TileJSON, not a dated tile path: OpenFreeMap retires old planet versions.
            tileUrl = "https://tiles.openfreemap.org/planet",
            glyphUrl = null,
            demUrl = "https://elevation-tiles-prod.s3.amazonaws.com/terrarium/{z}/{x}/{y}.png",
        ),
        allowedApiHosts = setOf(API_HOST),
    )

    fun client(
        context: Context,
        resolver: ConfigResolver = resolver(),
        fetcher: BootstrapFetcher = HttpsBootstrapFetcher(URL),
        file: String = LAST_KNOWN_GOOD_FILE,
        fetchTimeoutMs: Long = BootstrapClient.FETCH_TIMEOUT_MS,
    ): BootstrapClient {
        return BootstrapClient(resolver, fetcher, DataStoreLastKnownGood(store(context, file)), Dispatchers.IO, fetchTimeoutMs)
    }

    private fun store(context: Context, file: String): DataStore<Preferences> {
        val app = context.applicationContext
        return stores.computeIfAbsent(file) { name -> PreferenceDataStoreFactory.create { app.preferencesDataStoreFile(name) } }
    }

    /** Local erasure (Law 6): forgets the last-known-good endpoints; the next start fetches them again. */
    suspend fun clearCache(context: Context): Boolean {
        val store = store(context, LAST_KNOWN_GOOD_FILE)
        store.edit { it.clear() }
        return store.data.first().asMap().isEmpty()
    }
}
