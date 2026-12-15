package io.github.vedantjoshi23.kairos.feature.trip.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.vedantjoshi23.kairos.feature.trip.data.bootrecord.BootRecordStore
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import io.github.vedantjoshi23.kairos.feature.trip.domain.TripBootRecord
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Local erasure of BC1's data (Law 6; FEAT-LOCAL-ERASURE): ended trips, stops, notes, checklists
 * and alarms go; an armed trip and its boot record are never touched (Law 1); settings reset.
 */
@RunWith(AndroidJUnit4::class)
class TripErasureTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before fun setUp() = wipe()

    @After fun tearDown() = wipe()

    private fun wipe() {
        runBlocking { wipeNow() }
    }

    private suspend fun wipeNow() {
        // The test's own cleanup: end any trip it armed, then erase.
        val db = TripDatabase.get(context)
        db.dao().activeTrip()?.let { db.dao().deactivate(it.id) }
        BootRecordStore.clear(context)
        TripErasure.deleteEndedTrips(context)
    }

    private fun trip(id: String, active: Boolean) = StoredTrip(
        trip = TripEntity(id, 19.0, 72.8, "Home $id", TravelMode.RAIL.name, active),
        stops = listOf(StopEntity("s-$id", id, 0, "Grocer $id", 19.0, 72.8, "secret note", "PENDING", null, null)),
        items = listOf(ChecklistItemEntity("i-$id", "s-$id", 0, "milk", false)),
        alarms = listOf(AlarmEntity("a-$id", id, 500.0, "ARMED", stopId = "s-$id")),
    )

    @Test fun endedTripsAreDeletedWithEverythingTheyHold() = runBlocking {
        TripStore.save(context, trip("old1", active = false))
        TripStore.save(context, trip("old2", active = false))
        assertTrue(TripErasure.deleteEndedTrips(context))
        assertEquals(0, TripDatabase.get(context).erasureDao().endedRows())
        // A second run is a no-op that still confirms.
        assertTrue(TripErasure.deleteEndedTrips(context))
    }

    @Test fun anArmedTripIsLeftWholeWhenHistoryIsDeleted() = runBlocking {
        TripStore.save(context, trip("old", active = false))
        TripStore.save(context, trip("live", active = true))
        assertTrue(TripErasure.tripArmed(context))
        assertTrue(TripErasure.deleteEndedTrips(context))
        val live = TripStore.activeTrip(context)
        assertNotNull(live)
        assertEquals("live", live!!.trip.id)
        assertEquals(1, live.stops.size)
        assertEquals("secret note", live.stops[0].note)
        assertEquals(1, live.items.size)
        assertEquals(1, live.alarms.size)
    }

    @Test fun anArmedBootRecordIsKeptAndAnEndedOneIsCleared() = runBlocking {
        val armed = TripBootRecord("t1", true, "Home", listOf("ARMED"), null)
        BootRecordStore.write(context, armed)
        assertTrue(TripErasure.tripArmed(context))
        assertFalse(TripErasure.clearBootRecord(context))
        assertNotNull(BootRecordStore.read(context))

        BootRecordStore.write(context, armed.copy(armed = false))
        assertTrue(TripErasure.clearBootRecord(context))
        assertNull(BootRecordStore.read(context))
    }

    @Test fun settingsResetToTheirDefaults() = runBlocking {
        CommuteModeStore.set(context, TravelMode.CYCLE)
        LockScreenStore.set(context, false)
        assertTrue(TripErasure.resetSettings(context))
        assertNull(CommuteModeStore.flow(context).first())
        assertTrue(LockScreenStore.flow(context).first())
    }

    /** DIV-024 item 1: secure_delete and the truncating checkpoint leave no trace of an erased note in the files. */
    @Test fun anErasedNoteLeavesNoBytesInTheDatabaseOrItsLog() = runBlocking {
        val marker = "ZQX-MARKER-" + java.util.UUID.randomUUID()
        val stored = trip("marked", active = false)
        TripStore.save(context, stored.copy(stops = listOf(stored.stops[0].copy(note = marker))))
        val dbFile = context.getDatabasePath("trip.db")
        val wal = java.io.File(dbFile.path + "-wal")
        val before = dbFile.readBytes() + (if (wal.exists()) wal.readBytes() else ByteArray(0))
        assertTrue("the marker was stored", String(before, Charsets.ISO_8859_1).contains(marker))
        assertTrue(TripErasure.deleteEndedTrips(context))
        assertFalse("not in trip.db", String(dbFile.readBytes(), Charsets.ISO_8859_1).contains(marker))
        val log = if (wal.exists()) String(wal.readBytes(), Charsets.ISO_8859_1) else ""
        assertFalse("not in trip.db-wal", log.contains(marker))
    }
}
