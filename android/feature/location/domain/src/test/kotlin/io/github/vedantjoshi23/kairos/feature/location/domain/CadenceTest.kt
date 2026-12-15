package io.github.vedantjoshi23.kairos.feature.location.domain

import io.github.vedantjoshi23.kairos.feature.location.api.SamplingHint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** DOM-LOCATION v1.1.0 §4: the GUIDANCE hint is only ever denser, only in trip scope, and reverts at once. */
class CadenceTest {
    /** The times (ms) at which a source asked every [r.intervalMs] delivers a fix in [0, spanMs]. */
    private fun deliveries(r: SamplingRequest, spanMs: Long): Set<Long> = (0..spanMs step r.intervalMs).toSet()

    @Test fun guidanceIsDenserThanNormalAndOnlyInTripScope() {
        val normal = Cadence.request(tripScope = true, hint = SamplingHint.NORMAL)
        val guided = Cadence.request(tripScope = true, hint = SamplingHint.GUIDANCE)
        assertTrue(guided.intervalMs < normal.intervalMs)
        assertTrue(guided.minIntervalMs <= normal.minIntervalMs)
        assertEquals(1_000L, guided.intervalMs)
        // Outside trip scope the hint is ignored.
        assertEquals(Cadence.request(false, SamplingHint.NORMAL), Cadence.request(false, SamplingHint.GUIDANCE))
    }

    @Test fun theTripGetsASupersetOfTheNormalFixes() {
        val normal = deliveries(Cadence.request(true, SamplingHint.NORMAL), 120_000)
        val guided = deliveries(Cadence.request(true, SamplingHint.GUIDANCE), 120_000)
        assertTrue(guided.containsAll(normal), "every NORMAL fix is also delivered with GUIDANCE on")
        assertTrue(guided.size > normal.size)
    }

    @Test fun stoppingGuidanceRestoresNormalSamplingAtOnce() {
        val applied = mutableListOf<SamplingRequest>()
        val c = CadenceController(tripScope = true) { applied += it }
        c.start()
        c.set(SamplingHint.GUIDANCE)
        c.set(SamplingHint.GUIDANCE)
        c.set(SamplingHint.NORMAL)
        val normal = Cadence.request(true, SamplingHint.NORMAL)
        assertEquals(listOf(normal, Cadence.request(true, SamplingHint.GUIDANCE), normal), applied)
    }

    @Test fun anInUseCollectorNeverChangesCadence() {
        val applied = mutableListOf<SamplingRequest>()
        val c = CadenceController(tripScope = false) { applied += it }
        c.start()
        c.set(SamplingHint.GUIDANCE)
        c.set(SamplingHint.NORMAL)
        assertEquals(listOf(Cadence.request(false, SamplingHint.NORMAL)), applied)
    }
}
