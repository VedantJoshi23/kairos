package io.github.vedantjoshi23.kairos.core.config

import io.github.vedantjoshi23.kairos.core.config.ConfigResolver.Source
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BootstrapClientTest {
    private val builtIn = BootstrapConfig(
        apiBaseUrl = "https://kairos-api.duckdns.org/",
        tileUrl = "https://tiles.openfreemap.org/planet",
        glyphUrl = null,
        demUrl = "https://elevation-tiles-prod.s3.amazonaws.com/terrarium/{z}/{x}/{y}.png",
    )
    private val successor = builtIn.copy(apiBaseUrl = "https://kairos-next.duckdns.org/", tileUrl = "https://tiles.example.org/planet")
    private val resolver = ConfigResolver(builtIn, setOf("kairos-next.duckdns.org", "kairos-api.duckdns.org"))

    private class MemoryStore(var value: BootstrapConfig? = null, val failRead: Boolean = false) : LastKnownGoodStore {
        var writes = 0

        override suspend fun read(): BootstrapConfig? = if (failRead) throw IOException("disk") else value

        override suspend fun write(config: BootstrapConfig) {
            writes++
            value = config
        }
    }

    private fun TestScope.client(store: LastKnownGoodStore, fetcher: BootstrapFetcher) = BootstrapClient(resolver, fetcher, store, StandardTestDispatcher(testScheduler))

    @Test fun usesTheBuiltInDefaultBeforeAnyRefresh() = runTest {
        val c = client(MemoryStore(successor)) { error("not called") }
        assertEquals(ConfigResolver.Resolution(builtIn, Source.BUILT_IN), c.current())
    }

    @Test fun anAcceptedFileIsUsedAndKeptAsLastKnownGood() = runTest {
        val store = MemoryStore()
        val c = client(store) { BootstrapCodec.encode(successor) }
        assertEquals(ConfigResolver.Resolution(successor, Source.FETCHED), c.refresh())
        assertEquals(successor, store.value)
        assertEquals(Source.FETCHED, c.resolution.value.source)
        // Fetching the same file again does not rewrite the store.
        c.refresh()
        assertEquals(1, store.writes)
    }

    @Test fun anUnreachableFileFallsBackToLastKnownGood() = runTest {
        val store = MemoryStore(successor)
        val c = client(store) { throw IOException("offline") }
        assertEquals(ConfigResolver.Resolution(successor, Source.LAST_KNOWN_GOOD), c.refresh())
        assertEquals(0, store.writes)
    }

    @Test fun aRejectedHostIsIgnoredAndNeverStored() = runTest {
        // STD-SECURITY rule 4: another name in the same DDNS zone is not on the allowlist.
        val store = MemoryStore(successor)
        val evil = builtIn.copy(apiBaseUrl = "https://attacker.duckdns.org/")
        val c = client(store) { BootstrapCodec.encode(evil) }
        assertEquals(ConfigResolver.Resolution(successor, Source.LAST_KNOWN_GOOD), c.refresh())
        assertEquals(successor, store.value)
        assertEquals(0, store.writes)
    }

    @Test fun plainHttpEndpointsAreRejected() = runTest {
        val store = MemoryStore()
        val c = client(store) { BootstrapCodec.encode(builtIn.copy(tileUrl = "http://tiles.example.org/planet")) }
        assertEquals(Source.BUILT_IN, c.refresh().source)
        assertNull(store.value)
    }

    @Test fun withNothingUsableItIsTheBuiltInDefault() = runTest {
        val c = client(MemoryStore()) { "<html>404</html>" }
        assertEquals(ConfigResolver.Resolution(builtIn, Source.BUILT_IN), c.refresh())
        val none = client(MemoryStore()) { null }
        assertEquals(Source.BUILT_IN, none.refresh().source)
    }

    @Test fun aLastKnownGoodValueNoLongerAllowedIsNotUsed() = runTest {
        val dropped = builtIn.copy(apiBaseUrl = "https://old-api.duckdns.org/")
        val c = client(MemoryStore(dropped)) { throw IOException("offline") }
        assertEquals(Source.BUILT_IN, c.refresh().source)
    }

    @Test fun anUnreadableStoreStillTakesTheFetchedFile() = runTest {
        val c = client(MemoryStore(failRead = true)) { BootstrapCodec.encode(successor) }
        assertEquals(Source.FETCHED, c.refresh().source)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun aHangingFetchTimesOutToLastKnownGood() = runTest {
        // Law 9: the fetch is bounded; the map never waits on it.
        val c = client(MemoryStore(successor)) { awaitCancellation() }
        assertEquals(Source.LAST_KNOWN_GOOD, c.refresh().source)
        assertEquals(BootstrapClient.FETCH_TIMEOUT_MS, currentTime)
    }

    @Test fun lastKnownGoodIsInUseWhileTheFetchRuns() = runTest {
        lateinit var c: BootstrapClient
        var seenDuringFetch: Source? = null
        c = client(MemoryStore(successor)) {
            seenDuringFetch = c.current().source
            null
        }
        c.refresh()
        assertEquals(Source.LAST_KNOWN_GOOD, seenDuringFetch)
    }
}
