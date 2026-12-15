package io.github.vedantjoshi23.kairos.erasure

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Local erasure (Law 6; FEAT-LOCAL-ERASURE v1.0.1 §3 and §7; STD-TESTING rule 4): the request is
 * persisted before any deletion, every part confirms, a crash mid-erasure resumes on the next
 * start, a re-run is a no-op, "done" only after every part, and an armed trip is never touched (Law 1).
 */
class LocalErasureTest {
    private class Memory(var scope: ErasureScope? = null, var failWrite: Boolean = false) : PendingErasure {
        override fun read() = scope

        override fun write(scope: ErasureScope) {
            check(!failWrite) { "disk full" }
            this.scope = scope
        }

        override fun clear() {
            scope = null
        }
    }

    private class Device(
        var armed: Boolean = false,
        val unconfirmed: MutableSet<ErasurePart> = mutableSetOf(),
        var crashOn: ErasurePart? = null,
        val pendingAtFirstErase: Memory? = null,
    ) : ErasureTargets {
        val erased = mutableListOf<ErasurePart>()
        var pendingSeenBeforeFirstErase: ErasureScope? = null

        override suspend fun tripArmed() = armed

        override suspend fun erase(part: ErasurePart): Boolean {
            if (erased.isEmpty()) pendingSeenBeforeFirstErase = pendingAtFirstErase?.scope
            if (part == crashOn) throw CancellationException("process died")
            erased += part
            return part !in unconfirmed
        }
    }

    private fun <T> blocking(block: suspend () -> T): T = runBlocking { block() }

    @Test fun historyErasesOnlyTripsAndTheSummaryThenClearsTheRequest() {
        val pending = Memory()
        val device = Device()
        assertEquals(ErasureOutcome.Done, blocking { LocalErasure(device, pending).run(ErasureScope.TRIP_HISTORY) })
        assertEquals(listOf(ErasurePart.TRIPS, ErasurePart.SUMMARY), device.erased)
        assertNull(pending.scope)
    }

    @Test fun allDataErasesEveryPartOnTheDevice() {
        val device = Device()
        assertEquals(ErasureOutcome.Done, blocking { LocalErasure(device, Memory()).run(ErasureScope.ALL_DATA) })
        // Room (trip.db), DataStore, the device-protected boot record, caches and the crash report.
        assertEquals(ErasurePart.entries.toSet(), device.erased.toSet())
        assertTrue(ErasurePart.entries.size == device.erased.size)
    }

    @Test fun theRequestIsOnDiskBeforeTheFirstDeletion() {
        val pending = Memory()
        val device = Device(pendingAtFirstErase = pending)
        blocking { LocalErasure(device, pending).run(ErasureScope.ALL_DATA) }
        assertEquals(ErasureScope.ALL_DATA, device.pendingSeenBeforeFirstErase)
    }

    @Test fun aRunningTripBlocksEverythingAndNothingIsTouched() {
        val pending = Memory()
        val device = Device(armed = true)
        listOf(ErasureScope.TRIP_HISTORY, ErasureScope.ALL_DATA).forEach {
            assertEquals(ErasureOutcome.Blocked, blocking { LocalErasure(device, pending).run(it) })
        }
        assertEquals(emptyList(), device.erased)
        assertNull(pending.scope) // no request was even saved: the trip is never half-deleted (Law 1)
    }

    @Test fun aPartThatDoesNotConfirmIsReportedAndTheRequestStays() {
        val pending = Memory()
        val device = Device(unconfirmed = mutableSetOf(ErasurePart.CONSENT, ErasurePart.MAP_CACHE))
        val outcome = blocking { LocalErasure(device, pending).run(ErasureScope.ALL_DATA) }
        assertEquals(ErasureOutcome.Incomplete(listOf(ErasurePart.CONSENT, ErasurePart.MAP_CACHE)), outcome)
        assertEquals(ErasureScope.ALL_DATA, pending.scope)
        assertFalse(outcome == ErasureOutcome.Done)
    }

    @Test fun aPartThatThrowsCountsAsNotConfirmedAndTheRestStillRun() {
        val failures = mutableListOf<ErasurePart>()
        val device = object : ErasureTargets {
            override suspend fun tripArmed() = false

            override suspend fun erase(part: ErasurePart): Boolean = if (part == ErasurePart.SETTINGS) error("io") else true
        }
        val pending = Memory()
        val outcome = blocking { LocalErasure(device, pending) { part, _ -> failures += part }.run(ErasureScope.ALL_DATA) }
        assertEquals(ErasureOutcome.Incomplete(listOf(ErasurePart.SETTINGS)), outcome)
        assertEquals(listOf(ErasurePart.SETTINGS), failures)
        assertEquals(ErasureScope.ALL_DATA, pending.scope)
    }

    @Test fun aCrashMidErasureResumesOnTheNextStart() {
        val pending = Memory()
        val dying = Device(crashOn = ErasurePart.SETTINGS)
        runCatching { blocking { LocalErasure(dying, pending).run(ErasureScope.ALL_DATA) } }
        assertEquals(ErasureScope.ALL_DATA, pending.scope) // the request survived the "crash"
        assertTrue(ErasurePart.SETTINGS !in dying.erased)

        val next = Device()
        assertEquals(ErasureOutcome.Done, blocking { LocalErasure(next, pending).resume() })
        assertEquals(ErasurePart.entries.toSet(), next.erased.toSet())
        assertNull(pending.scope)
    }

    @Test fun aFinishedErasureHasNothingToResumeAndARerunIsANoOp() {
        val pending = Memory()
        val device = Device()
        val erasure = LocalErasure(device, pending)
        blocking { erasure.run(ErasureScope.TRIP_HISTORY) }
        assertNull(blocking { erasure.resume() })
        val before = device.erased.size
        assertEquals(ErasureOutcome.Done, blocking { erasure.run(ErasureScope.TRIP_HISTORY) })
        assertEquals(before * 2, device.erased.size) // the same idempotent deletions, nothing else
        assertNull(pending.scope)
    }

    @Test fun withNoPendingRequestResumeErasesNothingOnAnyStartOrTripEnd() {
        // Item 7 (Law 6): resume() is called at every app start and every trip end. With no request pending it
        // must touch no part, armed or not, however often it is called, and must not create a request.
        for (armed in listOf(false, true)) {
            val pending = Memory()
            val device = Device(armed = armed)
            val erasure = LocalErasure(device, pending)
            repeat(3) { assertNull(blocking { erasure.resume() }) }
            assertTrue(device.erased.isEmpty(), "armed=$armed: nothing may be erased")
            assertNull(pending.scope)
        }
    }

    @Test fun anUnreadableOrAbsentRequestFileNeverCountsAsARequest() {
        val dir = kotlin.io.path.createTempDirectory("erasure").toFile()
        try {
            val file = File(dir, "erasure_pending")
            val device = Device()
            val erasure = LocalErasure(device, FilePendingErasure(file))
            assertNull(blocking { erasure.resume() }) // no file
            file.writeText("garbage")
            assertNull(blocking { erasure.resume() }) // unreadable
            assertTrue(device.erased.isEmpty())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun aPendingRequestWaitsWhileATripIsArmed() {
        val pending = Memory(ErasureScope.ALL_DATA)
        val device = Device(armed = true)
        assertEquals(ErasureOutcome.Blocked, blocking { LocalErasure(device, pending).resume() })
        assertEquals(emptyList(), device.erased)
        assertEquals(ErasureScope.ALL_DATA, pending.scope)
        device.armed = false
        assertEquals(ErasureOutcome.Done, blocking { LocalErasure(device, pending).resume() })
        assertNull(pending.scope)
    }

    @Test fun aSmallerRequestNeverShrinksAPendingLargerOne() {
        val pending = Memory(ErasureScope.ALL_DATA)
        val device = Device()
        blocking { LocalErasure(device, pending).run(ErasureScope.TRIP_HISTORY) }
        assertEquals(ErasurePart.entries.toSet(), device.erased.toSet())
    }

    @Test fun ifTheRequestCannotBeSavedNothingIsDeleted() {
        val device = Device()
        val outcome = blocking { LocalErasure(device, Memory(failWrite = true)).run(ErasureScope.ALL_DATA) }
        assertIs<ErasureOutcome.Incomplete>(outcome)
        assertEquals(emptyList(), device.erased)
    }

    @Test fun theRequestFileRoundTripsAndAnUnreadableOneReadsAsNone() {
        val dir = kotlin.io.path.createTempDirectory("erasure").toFile()
        try {
            val pending = FilePendingErasure(File(dir, "erasure_pending"))
            assertNull(pending.read())
            pending.write(ErasureScope.TRIP_HISTORY)
            assertEquals(ErasureScope.TRIP_HISTORY, pending.read())
            pending.write(ErasureScope.ALL_DATA)
            assertEquals(ErasureScope.ALL_DATA, FilePendingErasure(File(dir, "erasure_pending")).read())
            File(dir, "erasure_pending").writeText("garbage")
            assertNull(pending.read())
            pending.clear()
            assertNull(pending.read())
            assertEquals(emptyList(), dir.listFiles()!!.toList()) // no temp file is left behind
        } finally {
            dir.deleteRecursively()
        }
    }
}
