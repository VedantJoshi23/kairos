package io.github.vedantjoshi23.kairos

import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.vedantjoshi23.kairos.core.config.BootstrapCodec
import io.github.vedantjoshi23.kairos.core.config.ConfigResolver.Source
import io.github.vedantjoshi23.kairos.erasure.AppErasure
import io.github.vedantjoshi23.kairos.erasure.ErasureOutcome
import io.github.vedantjoshi23.kairos.erasure.ErasurePart
import io.github.vedantjoshi23.kairos.erasure.ErasureScope
import io.github.vedantjoshi23.kairos.feature.location.api.ConsentApi
import io.github.vedantjoshi23.kairos.feature.location.api.ConsentKind
import io.github.vedantjoshi23.kairos.feature.location.data.ConsentStore
import io.github.vedantjoshi23.kairos.feature.trip.data.AlarmDefaultsStore
import io.github.vedantjoshi23.kairos.feature.trip.data.AlarmEntity
import io.github.vedantjoshi23.kairos.feature.trip.data.ChecklistItemEntity
import io.github.vedantjoshi23.kairos.feature.trip.data.CommuteModeStore
import io.github.vedantjoshi23.kairos.feature.trip.data.StopEntity
import io.github.vedantjoshi23.kairos.feature.trip.data.StoredTrip
import io.github.vedantjoshi23.kairos.feature.trip.data.TripEntity
import io.github.vedantjoshi23.kairos.feature.trip.data.TripStore
import io.github.vedantjoshi23.kairos.feature.trip.data.TripSummaryStore
import io.github.vedantjoshi23.kairos.feature.trip.data.bootrecord.BootRecordStore
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmDefaults
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopState
import io.github.vedantjoshi23.kairos.feature.trip.domain.SummaryStop
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import io.github.vedantjoshi23.kairos.feature.trip.domain.TripBootRecord
import io.github.vedantjoshi23.kairos.feature.trip.domain.TripSummary
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Local erasure wired to the device (Law 6; FEAT-LOCAL-ERASURE v1.1.0 section 9; DIV-024 item 3):
 * every part is seeded, then [AppErasure] erases it and each part is read back empty; an armed
 * trip blocks it with every seed intact (Law 1); a pending request finishes on resume.
 */
@RunWith(AndroidJUnit4::class)
class AppErasureTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val consent: ConsentApi = ConsentStore(context)
    private val pendingFile = File(context.noBackupFilesDir, "erasure_pending")

    @Before fun setUp() = runBlocking {
        reset()
    }

    @After fun tearDown() = runBlocking {
        reset()
    }

    /** Back to nothing, whatever a failed run left, including an armed trip the test made. */
    private suspend fun reset() {
        pendingFile.delete()
        BootRecordStore.clear(context)
        TripStore.save(context, trip("armed", active = false))
        AppErasure.start(context, consent, ErasureScope.ALL_DATA).await()
        pendingFile.delete()
    }

    private fun trip(id: String, active: Boolean) = StoredTrip(
        trip = TripEntity(id, 19.0, 72.8, "Home $id", TravelMode.RAIL.name, active),
        stops = listOf(StopEntity("s-$id", id, 0, "Grocer $id", 19.0, 72.8, "a note", "PENDING", null, null)),
        items = listOf(ChecklistItemEntity("i-$id", "s-$id", 0, "milk", false)),
        alarms = listOf(AlarmEntity("a-$id", id, 500.0, "ARMED", stopId = "s-$id")),
    )

    private suspend fun seedEverything() {
        TripStore.save(context, trip("ended", active = false))
        TripSummaryStore.set(context, TripSummary("ended", listOf(SummaryStop("Grocer", StopState.DONE, listOf("milk")))))
        BootRecordStore.write(context, TripBootRecord("ended", armed = false, destinationLabel = "Home", alarmStates = emptyList(), heartbeat = null))
        MapSettings(context).setFlat(true)
        AlarmDefaultsStore.set(context, AlarmDefaults())
        CommuteModeStore.set(context, TravelMode.RAIL)
        consent.record(ConsentKind.LOCATION_DISCLOSURE, granted = true)
        CrashGuard.record(context, "AppErasureTest", RuntimeException("seed"))
        File(context.cacheDir, "seed.tmp").writeText("x")
        context.externalCacheDir?.let { File(it, "seed.tmp").writeText("x") }
        val config = Bootstrap.resolver().resolve(null, null).config
        Bootstrap.client(context, fetcher = { BootstrapCodec.encode(config.copy(tileUrl = "https://tiles.example.org/planet")) }).refresh()
    }

    private fun tripRows(): Int {
        val path = context.getDatabasePath("trip.db").path
        return SQLiteDatabase.openDatabase(path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            listOf("trip", "stop", "alarm", "checklist_item").sumOf { table ->
                db.rawQuery("SELECT COUNT(*) FROM $table", null).use { cursor ->
                    cursor.moveToFirst()
                    cursor.getInt(0)
                }
            }
        }
    }

    /** Which parts hold something. MAP_CACHE cannot be seeded without the map engine (it is cleared by the part itself). */
    private suspend fun present(): Set<ErasurePart> = buildSet {
        if (tripRows() > 0) add(ErasurePart.TRIPS)
        if (TripSummaryStore.flow(context).first() != null) add(ErasurePart.SUMMARY)
        if (BootRecordStore.read(context) != null) add(ErasurePart.BOOT_RECORD)
        if (MapSettings(context).flat(false).first() || CommuteModeStore.flow(context).first() != null) add(ErasurePart.SETTINGS)
        if (consent.isInForce(ConsentKind.LOCATION_DISCLOSURE)) add(ErasurePart.CONSENT)
        if (CrashGuard.lastCrash(context) != null) add(ErasurePart.CRASH_REPORT)
        val cached = Bootstrap.client(context, fetcher = { throw java.io.IOException("offline") }).refresh().source == Source.LAST_KNOWN_GOOD
        val files = listOfNotNull(context.cacheDir, context.externalCacheDir).any { !it.listFiles().isNullOrEmpty() }
        if (cached || files) add(ErasurePart.APP_CACHE)
    }

    private val seeded = ErasurePart.entries.toSet() - ErasurePart.MAP_CACHE

    @Test fun everyPartIsErasedAndNoRequestIsLeft() = runBlocking {
        seedEverything()
        assertEquals(seeded, present())
        assertEquals(ErasureOutcome.Done, AppErasure.start(context, consent, ErasureScope.ALL_DATA).await())
        assertEquals(emptySet<ErasurePart>(), present())
        assertFalse("no erasure_pending", pendingFile.exists())
    }

    @Test fun anArmedTripBlocksErasureAndLeavesEverySeed() = runBlocking {
        seedEverything()
        TripStore.save(context, trip("armed", active = true))
        assertEquals(ErasureOutcome.Blocked, AppErasure.start(context, consent, ErasureScope.ALL_DATA).await())
        assertEquals(seeded, present())
        assertFalse("no erasure_pending", pendingFile.exists())
    }

    @Test fun anArmedBootRecordBlocksErasureAndLeavesEverySeed() = runBlocking {
        seedEverything()
        BootRecordStore.write(context, TripBootRecord("armed", armed = true, destinationLabel = "Home", alarmStates = emptyList(), heartbeat = null))
        assertEquals(ErasureOutcome.Blocked, AppErasure.start(context, consent, ErasureScope.ALL_DATA).await())
        assertTrue(ErasurePart.TRIPS in present())
        assertFalse("no erasure_pending", pendingFile.exists())
    }

    @Test fun aPendingRequestFinishesOnResume() = runBlocking {
        seedEverything()
        pendingFile.writeText(ErasureScope.ALL_DATA.name)
        AppErasure.resumeWhenUnlocked(context, consent = { consent })
        val deadline = System.currentTimeMillis() + RESUME_WAIT_MS
        while (pendingFile.exists() && System.currentTimeMillis() < deadline) Thread.sleep(POLL_MS)
        assertFalse("the request finished", pendingFile.exists())
        assertEquals(emptySet<ErasurePart>(), present())
    }

    private companion object {
        const val RESUME_WAIT_MS = 30_000L
        const val POLL_MS = 200L
    }
}
