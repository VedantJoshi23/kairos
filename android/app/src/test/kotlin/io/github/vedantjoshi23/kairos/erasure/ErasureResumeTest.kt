package io.github.vedantjoshi23.kairos.erasure

import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

/** DIV-024 items 4 and 5: the after-unlock retry and the retry when a trip ends (Law 6; Law 1). */
class ErasureResumeTest {
    @Test fun anUnlockedStartResumesAtOnceAndRegistersNothing() {
        var runs = 0
        var registered = false
        ErasureResume.whenUnlocked({ true }, { registered = true }) { runs++ }
        assertEquals(1, runs)
        assertEquals(false, registered)
    }

    @Test fun aLockedStartWaitsForTheUnlockThenRunsOnce() {
        var runs = 0
        var onUnlocked: (() -> Unit)? = null
        ErasureResume.whenUnlocked({ false }, { onUnlocked = it }) { runs++ }
        assertEquals(0, runs)
        onUnlocked!!()
        onUnlocked!!()
        assertEquals(1, runs)
    }

    @Test fun aTripEndingResumesButStartUpAndRunningDoNot() = runBlocking {
        var runs = 0
        ErasureResume.whenTripEnds(flowOf(false, true, true)) { runs++ }
        assertEquals(0, runs)
        ErasureResume.whenTripEnds(flowOf(false, true, false, true, false)) { runs++ }
        assertEquals(2, runs)
    }

    @Test fun aBlockedRequestIsFinishedWhenTheTripEnds() = runBlocking {
        val device = object : ErasureTargets {
            var armed = true
            val erased = mutableListOf<ErasurePart>()

            override suspend fun tripArmed() = armed

            override suspend fun erase(part: ErasurePart): Boolean = erased.add(part)
        }
        var saved: ErasureScope? = ErasureScope.ALL_DATA
        val pending = object : PendingErasure {
            override fun read() = saved

            override fun write(scope: ErasureScope) {
                saved = scope
            }

            override fun clear() {
                saved = null
            }
        }
        val erasure = LocalErasure(device, pending)
        assertEquals(ErasureOutcome.Blocked, erasure.resume())
        device.armed = false
        ErasureResume.whenTripEnds(flowOf(true, false)) { erasure.resume() }
        assertEquals(ErasureScope.ALL_DATA.parts, device.erased)
        assertEquals(null, saved)
    }
}
