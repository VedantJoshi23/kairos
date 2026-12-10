package io.github.vedantjoshi23.kairos.feature.trip.platform

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.vedantjoshi23.kairos.core.kernel.AlarmId
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.core.kernel.TripId
import io.github.vedantjoshi23.kairos.feature.trip.data.TripStore
import io.github.vedantjoshi23.kairos.feature.trip.data.bootrecord.BootRecordStore
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmContent
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmPlan
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmState
import io.github.vedantjoshi23.kairos.feature.trip.domain.ChecklistItem
import io.github.vedantjoshi23.kairos.feature.trip.domain.Fix
import io.github.vedantjoshi23.kairos.feature.trip.domain.FixSource
import io.github.vedantjoshi23.kairos.feature.trip.domain.Heartbeat
import io.github.vedantjoshi23.kairos.feature.trip.domain.ItemId
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopId
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopPlan
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopState
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import io.github.vedantjoshi23.kairos.feature.trip.domain.TripSession
import io.github.vedantjoshi23.kairos.feature.trip.domain.VibrationPatternId
import io.github.vedantjoshi23.kairos.feature.trip.platform.SafetyDevice.context
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Where an errand's data lives (FEAT-ERRAND-TRIP §6; DOM-TRIP Invariant 17; STD-DATABASE
 * rule 2). Stop notes, checklist items and alarm names go to trip.db in credential-encrypted
 * storage only. Device-protected storage, which the boot path reads before unlock, holds the
 * TripBootRecord with stop labels and nothing else.
 */
@RunWith(AndroidJUnit4::class)
class ErrandStorageTest {
    private val base = LatLng(51.5, -0.12)
    private val tripId = TripId("errand-storage-test")

    private fun at(kmNorth: Double) = LatLng(base.lat + kmNorth / 111.195, base.lon)

    /** Three stops whose notes, items and alarm names carry a marker that must never reach DP storage. */
    private fun session(): TripSession {
        val plan = listOf("A" to 0.0, "B" to 2.0, "C" to 4.0).map { (name, km) ->
            StopPlan(
                StopId("stop-$name"),
                "Shop $name",
                at(km),
                listOf(AlarmPlan(AlarmId("alarm-$name"), 300.0, AlarmContent.of("PRIVATE-ALARM-$name", "PRIVATE-DESC-$name", null, VibrationPatternId.HEARTBEAT))),
                note = "PRIVATE-NOTE-$name",
                items = listOf(ChecklistItem(ItemId("item-$name-1"), "PRIVATE-ITEM-$name"), ChecklistItem(ItemId("item-$name-2"), "bread")),
            )
        }
        return TripSession.start(tripId, TravelMode.WALK, plan, 0).first
    }

    @After
    fun tearDown() = runBlocking {
        BootRecordStore.clear(context)
        // Leave no active trip behind for the other tests' resume paths.
        val s = session()
        s.end()
        TripStore.save(context, TripRecords.toStored(s, System.currentTimeMillis(), 0))
    }

    private fun filesUnder(dir: File): List<File> = dir.walkTopDown().filter { it.isFile }.toList()

    @Test
    fun deviceProtectedStorageHoldsStopLabelsButNoNotesItemsOrAlarmNames() = runBlocking {
        val s = session()
        s.onFix(Fix(at(0.0), 10.0, 1_000, FixSource.GPS)) // A rings
        s.setItemChecked(StopId("stop-A"), ItemId("item-A-1"), true, 1_500)
        TripStore.save(context, TripRecords.toStored(s, System.currentTimeMillis(), 2_000))
        BootRecordStore.write(context, s.bootRecord(Heartbeat(System.currentTimeMillis(), 2_000, 1)))

        val record = BootRecordStore.read(context)
        assertNotNull(record)
        assertEquals(listOf("Shop A", "Shop B", "Shop C"), record!!.armedStopLabels)
        assertEquals(3, record.armedStopCount)

        val dp = context.createDeviceProtectedStorageContext().dataDir
        val dpFiles = filesUnder(dp)
        assertTrue("No DP files found under $dp", dpFiles.isNotEmpty())
        val dpBytes = dpFiles.joinToString("\n") { String(it.readBytes(), Charsets.ISO_8859_1) }
        assertTrue("The stop labels are not in DP storage", dpBytes.contains("Shop B"))
        assertFalse("User text reached device-protected storage: ${dpFiles.map { it.name }}", dpBytes.contains("PRIVATE"))
        assertFalse("trip.db is in device-protected storage", dpFiles.any { it.name.startsWith("trip.db") })

        // The text is where it belongs: in CE trip.db, which only the unlocked app reads.
        val stored = TripStore.activeTrip(context)
        assertNotNull(stored)
        assertEquals(listOf("PRIVATE-NOTE-A", "PRIVATE-NOTE-B", "PRIVATE-NOTE-C"), stored!!.stops.map { it.note })
        assertTrue(stored.items.any { it.text == "PRIVATE-ITEM-B" })
        assertTrue(File(context.dataDir, "databases/trip.db").exists())
    }

    @Test
    fun aStoredErrandResumesWithItsStopsOrderTicksAndAlarms() = runBlocking {
        val s = session()
        s.onFix(Fix(at(0.0), 10.0, 1_000, FixSource.GPS)) // A rings and arrives
        s.snooze(AlarmId("alarm-A"), 2_000)
        s.setItemChecked(StopId("stop-A"), ItemId("item-A-1"), true, 2_500)
        s.reorderStops(listOf(StopId("stop-C"), StopId("stop-A"), StopId("stop-B")), 3_000)
        s.removeStop(StopId("stop-B"), 3_500)
        val wallNow = System.currentTimeMillis()
        TripStore.save(context, TripRecords.toStored(s, wallNow, 4_000))

        // After a restart: a new elapsed-time base, the same wall clock.
        val stored = TripStore.activeTrip(context)!!
        val stops = TripRecords.toStops(stored, wallNow, 100_000)
        assertEquals(listOf("stop-C", "stop-A", "stop-B"), stops.map { it.id.value })
        assertEquals(listOf(StopState.PENDING, StopState.ARRIVED, StopState.REMOVED), stops.map { it.state })
        val a = stops[1]
        assertEquals(1_000L + 96_000L, a.arrivedAtElapsedMs) // 3 s before the save, on the new base
        assertEquals(listOf(true, false), a.items.map { it.checked })
        assertEquals("PRIVATE-ALARM-A", a.alarms.single().content.name)

        val (resumed, effects) = TripSession.restore(tripId, TravelMode.WALK, stops, 100_000)
        assertEquals(AlarmState.FIRED, resumed.stop(StopId("stop-A"))!!.alarms.single().state)
        assertEquals(1, effects.count { it is io.github.vedantjoshi23.kairos.feature.trip.domain.TripEffect.Raise })
        assertEquals(StopId("stop-C"), resumed.nextStop.id)
        assertEquals(AlarmState.DISMISSED, resumed.stop(StopId("stop-B"))!!.alarms.single().state)
    }

    @Test
    fun aTripWithNoStopRowsResumesAsOneStop() {
        val (s, _) = TripSession.start(
            tripId,
            io.github.vedantjoshi23.kairos.feature.trip.domain.Destination(base, "Dropped pin"),
            TravelMode.RAIL,
            listOf(AlarmId("w") to 2_000.0),
            0,
        )
        val stored = TripRecords.toStored(s, 0, 0)
        val legacy = stored.copy(stops = emptyList(), alarms = stored.alarms.map { it.copy(stopId = null) })
        val stops = TripRecords.toStops(legacy, 0, 0)
        assertEquals(TripSession.singleStopId(tripId), stops.single().id)
        assertEquals("Dropped pin", stops.single().name)
        assertEquals(listOf(AlarmId("w")), stops.single().alarms.map { it.id })
        // An alarm whose stop row is missing joins the first stop rather than being lost (Law 1).
        val orphan = stored.copy(alarms = stored.alarms.map { it.copy(stopId = "gone") })
        assertEquals(listOf(AlarmId("w")), TripRecords.toStops(orphan, 0, 0).single().alarms.map { it.id })
    }
}
