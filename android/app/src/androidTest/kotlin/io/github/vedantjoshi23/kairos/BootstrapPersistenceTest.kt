package io.github.vedantjoshi23.kairos

import android.os.SystemClock
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.vedantjoshi23.kairos.core.config.BootstrapCodec
import io.github.vedantjoshi23.kairos.core.config.BootstrapFetcher
import io.github.vedantjoshi23.kairos.core.config.ConfigResolver.Source
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters
import java.io.IOException

/**
 * FEAT-SKINNED-MAP §3 (DIV-003) on a device, with the app's own wiring ([Bootstrap.client]:
 * the built-in endpoints, the exact-host allowlist and the last-known-good DataStore in CE
 * storage) and a fake fetcher, so no network is used. The tests share one last-known-good
 * file (not the app's own) and run in order: an accepted file is stored, then kept when the
 * fetch fails, then kept when a fetched file names a host outside the allowlist.
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class BootstrapPersistenceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val builtIn = Bootstrap.resolver().resolve(null, null).config
    private val successorTiles = builtIn.copy(tileUrl = "https://tiles.example.org/planet")

    private fun client(fetcher: BootstrapFetcher, timeoutMs: Long = 2_000) = Bootstrap.client(context, fetcher = fetcher, file = FILE, fetchTimeoutMs = timeoutMs)

    @Test fun a_withNothingStoredAFailedFetchUsesTheBuiltInEndpoints() = runBlocking {
        val resolution = client({ throw IOException("offline") }).refresh()
        assertEquals(Source.BUILT_IN, resolution.source)
        assertEquals(builtIn, resolution.config)
    }

    @Test fun b_anAcceptedFileIsUsedAndPersisted() = runBlocking {
        val resolution = client({ BootstrapCodec.encode(successorTiles) }).refresh()
        assertEquals(Source.FETCHED, resolution.source)
        assertEquals(successorTiles, resolution.config)
        assertTrue("last-known-good is on disk", context.preferencesDataStoreFile(FILE).length() > 0)
    }

    @Test fun c_anUnreachableFileFallsBackToLastKnownGood() = runBlocking {
        val resolution = client({ throw IOException("offline") }).refresh()
        assertEquals(Source.LAST_KNOWN_GOOD, resolution.source)
        assertEquals(successorTiles, resolution.config)
    }

    @Test fun d_aHostOutsideTheAllowlistIsIgnored() = runBlocking {
        val evil = successorTiles.copy(apiBaseUrl = "https://attacker.duckdns.org/", tileUrl = "https://evil.example/planet")
        val resolution = client({ BootstrapCodec.encode(evil) }).refresh()
        assertEquals(Source.LAST_KNOWN_GOOD, resolution.source)
        assertEquals(successorTiles, resolution.config)
    }

    @Test fun e_aHangingFetchIsBoundedByItsTimeout() = runBlocking {
        val started = SystemClock.elapsedRealtime()
        val resolution = client({ awaitCancellation() }, timeoutMs = 500).refresh()
        assertEquals(Source.LAST_KNOWN_GOOD, resolution.source)
        assertTrue("refresh returned within the timeout", SystemClock.elapsedRealtime() - started < 5_000)
    }

    companion object {
        private const val FILE = "bootstrap_last_known_good_test"

        @JvmStatic @AfterClass
        fun cleanUp() {
            InstrumentationRegistry.getInstrumentation().targetContext.preferencesDataStoreFile(FILE).delete()
        }
    }
}
