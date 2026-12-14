package io.github.vedantjoshi23.kairos.gateway

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LimitsTest {
    @Test fun theGateSpacesRequestsAtTheProviderPace() = runBlocking<Unit> {
        // DOM-GATEWAY Invariant 1: at most one request per second across every client.
        val clock = FakeClock()
        val waits = mutableListOf<Long>()
        val gate = ProviderGate("osrm", 1_000, 2_500, clock) { waits += it }
        repeat(3) { assertTrue(gate.acquire()) }
        assertEquals(listOf(1_000L, 2_000L), waits)
        assertFalse(gate.acquire(), "a slot more than 2.5 s away is refused, not queued")
        clock.now += 3_000
        assertTrue(gate.acquire())
    }

    @Test fun theGateRefusesEverythingWhileCoolingOff() = runBlocking<Unit> {
        val clock = FakeClock()
        val gate = ProviderGate("photon", 0, 1_000, clock) {}
        gate.coolOff(60_000)
        assertTrue(gate.coolingOff())
        assertFalse(gate.acquire())
        clock.now += 60_001
        assertTrue(gate.acquire())
    }

    @Test fun theClientLimiterCountsPerClientPerMinute() {
        val clock = FakeClock()
        val limiter = ClientLimiter(2, clock)
        assertNull(limiter.tryAcquire("a"))
        assertNull(limiter.tryAcquire("a"))
        assertEquals(60L, limiter.tryAcquire("a"))
        assertNull(limiter.tryAcquire("b"))
        clock.now += 45_000
        assertEquals(15L, limiter.tryAcquire("a"))
        clock.now += 15_000
        assertNull(limiter.tryAcquire("a"))
    }

    @Test fun clientKeysAreSaltedHashes() {
        val keys = ClientKeys()
        val key = keys.of("203.0.113.7")
        assertEquals(key, keys.of("203.0.113.7"))
        assertFalse(key.contains("203"))
        assertNotEquals(key, ClientKeys().of("203.0.113.7"), "each process has its own salt")
    }

    @Test fun theCacheExpiresAndStaysBounded() {
        val clock = FakeClock()
        val cache = TtlCache<String, Int>(2, 1_000, clock)
        cache.put("a", 1)
        assertEquals(1, cache.get("a"))
        clock.now += 1_001
        assertNull(cache.get("a"))
        cache.put("b", 2)
        cache.put("c", 3)
        cache.put("d", 4)
        assertEquals(2, cache.size())
        assertNull(cache.get("b"))
    }

    @Test fun coarseningRoundsToTheDocumentedPrecision() {
        assertEquals(Point(28.61, 77.21), Coarse.bias(Point(Secret.LAT, Secret.LON)))
        assertEquals(Point(28.6139, 77.209), Coarse.point(Point(Secret.LAT, Secret.LON)))
        assertEquals("0.0001", 0.0001.plain())
        assertEquals("-12.5", (-12.50).plain())
    }
}
