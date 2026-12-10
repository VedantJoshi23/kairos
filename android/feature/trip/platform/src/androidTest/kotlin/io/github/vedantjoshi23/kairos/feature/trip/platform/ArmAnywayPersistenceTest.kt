package io.github.vedantjoshi23.kairos.feature.trip.platform

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.vedantjoshi23.kairos.core.kernel.AlarmId
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.core.kernel.TripId
import io.github.vedantjoshi23.kairos.feature.trip.data.TripStore
import io.github.vedantjoshi23.kairos.feature.trip.data.bootrecord.BootRecordStore
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmState
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmTriggerMode
import io.github.vedantjoshi23.kairos.feature.trip.domain.Destination
import io.github.vedantjoshi23.kairos.feature.trip.domain.ElapsedClock
import io.github.vedantjoshi23.kairos.feature.trip.domain.Fix
import io.github.vedantjoshi23.kairos.feature.trip.domain.FixSource
import io.github.vedantjoshi23.kairos.feature.trip.domain.Heartbeat
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import io.github.vedantjoshi23.kairos.feature.trip.domain.TripEffect
import io.github.vedantjoshi23.kairos.feature.trip.domain.TripEvent
import io.github.vedantjoshi23.kairos.feature.trip.domain.TripSession
import io.github.vedantjoshi23.kairos.feature.trip.platform.SafetyDevice.context
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * R4 "Arm anyway" survives a restart (FEAT-ARRIVAL-ALARM §3; DIV-009 criterion 4;
 * DISC-DATA-MODEL v1.5.2). An alarm armed inside its radius is pending until the first fix,
 * which confirms it as ARRIVAL if fresh and accurate inside, and makes it RADIUS otherwise. A
 * confirmed alarm is stored in trip.db with its
 * trigger mode and listed in TripBootRecord; after the process dies and the trip is resumed
 * (R25), it still waits for the arrival distance instead of ringing at once. A pending alarm
 * resumes as RADIUS. The clock is a fake elapsed realtime ([now]).
 */
@RunWith(AndroidJUnit4::class)
class ArmAnywayPersistenceTest {
    private val base = LatLng(51.5, -0.12)
    private val tripId = TripId("arm-anyway-persistence-test")
    private val anyway = AlarmId("anyway")
    private val outer = AlarmId("outer")
    private var now = 0L
    private val clock = ElapsedClock { now }

    private fun at(kmNorth: Double) = LatLng(base.lat + kmNorth / 111.195, base.lon)

    /** Rail to a stop 10 km north: a 10 km 'Arm anyway' alarm and a 2 km radius alarm, armed from [base]. */
    private fun armed(): TripSession {
        val radii = listOf(10_000.0, 2_000.0)
        val modes = io.github.vedantjoshi23.kairos.feature.trip.domain.ArrivalPolicy.triggerModesForArmAnyway(10_000.0, radii)
        assertEquals(listOf(AlarmTriggerMode.PENDING_ARRIVAL, AlarmTriggerMode.RADIUS), modes)
        return TripSession.start(
            tripId,
            Destination(at(10.0), "Station"),
            TravelMode.RAIL,
            listOf(anyway to radii[0], outer to radii[1]),
            now,
            triggerModes = mapOf(anyway to modes[0], outer to modes[1]),
            clock = clock,
        ).first
    }

    private fun List<TripEffect>.fired() = filterIsInstance<TripEffect.Publish>().map { it.event }.filterIsInstance<TripEvent.AlarmFired>().map { it.alarmId }

    @After
    fun tearDown() = runBlocking {
        BootRecordStore.clear(context)
        // Leave no active trip behind for the other tests' resume paths.
        val s = armed()
        s.end()
        TripStore.save(context, TripRecords.toStored(s, System.currentTimeMillis(), 0))
    }

    @Test
    fun armAnyway_killAndResume_stillWaitsForTheArrivalDistance() = runBlocking {
        val s = armed()
        now = 1_000
        assertTrue("inside the radius at 5 km: no ring", s.onFix(Fix(at(5.0), 10.0, 1_000, FixSource.GPS)).fired().isEmpty())
        assertEquals("a fresh, accurate fix confirms it", AlarmTriggerMode.ARRIVAL, s.alarms.first { it.id == anyway }.triggerMode)
        val wallNow = System.currentTimeMillis()
        TripStore.save(context, TripRecords.toStored(s, wallNow, 2_000))
        BootRecordStore.write(context, s.bootRecord(Heartbeat(wallNow, 2_000, 1)))

        // The process dies. The boot path reads the DP record; the trip keeps its alarms' modes.
        val record = BootRecordStore.read(context)!!
        assertEquals(listOf("ARMED", "ARMED"), record.alarmStates)
        assertEquals(listOf("ARRIVAL", "RADIUS"), record.alarmTriggerModes)

        // R25 resume after unlock, on a new elapsed-time base.
        val stored = TripStore.activeTrip(context)!!
        assertEquals(mapOf("anyway" to "ARRIVAL", "outer" to "RADIUS"), stored.alarms.associate { it.id to it.triggerMode })
        val stops = TripRecords.toStops(stored, wallNow, 500_000)
        val (resumed, effects) = TripSession.restore(tripId, TravelMode.valueOf(stored.trip.mode), stops, 500_000, stored.trip.r3SpeedCapMps)
        assertTrue("nothing had fired, so nothing re-rings", effects.none { it is TripEffect.Raise })
        assertEquals(AlarmTriggerMode.ARRIVAL, resumed.alarms.first { it.id == anyway }.triggerMode)

        // Still inside the radius, short of 500 m: the 'Arm anyway' alarm does not ring.
        assertTrue(resumed.onFix(Fix(at(7.0), 10.0, 501_000, FixSource.GPS)).fired().isEmpty())
        // The radius alarm rings at its radius, as before.
        assertEquals(listOf(outer), resumed.onFix(Fix(at(8.5), 10.0, 502_000, FixSource.GPS)).fired())
        assertEquals(AlarmState.ARMED, resumed.alarms.first { it.id == anyway }.state)
        // At rail's 500 m arrival distance, it rings.
        assertEquals(listOf(anyway), resumed.onFix(Fix(at(9.6), 10.0, 503_000, FixSource.GPS)).fired())
    }

    @Test
    fun aRestartWhilePendingResumesAsRadius() = runBlocking {
        val s = armed()
        now = 40_000 // no fix yet, so the first fix has not resolved it
        assertEquals(AlarmTriggerMode.PENDING_ARRIVAL, s.alarms.first { it.id == anyway }.triggerMode)
        val wallNow = System.currentTimeMillis()
        TripStore.save(context, TripRecords.toStored(s, wallNow, 41_000))
        BootRecordStore.write(context, s.bootRecord(Heartbeat(wallNow, 41_000, 1)))
        assertEquals(listOf("PENDING_ARRIVAL", "RADIUS"), BootRecordStore.read(context)!!.alarmTriggerModes)

        val stored = TripStore.activeTrip(context)!!
        assertEquals("PENDING_ARRIVAL", stored.alarms.first { it.id == "anyway" }.triggerMode)
        now = 500_000
        val (resumed, _) = TripSession.restore(tripId, TravelMode.RAIL, TripRecords.toStops(stored, wallNow, now), now, clock = clock)
        assertEquals(AlarmTriggerMode.RADIUS, resumed.alarms.first { it.id == anyway }.triggerMode)
        assertEquals("rings at the radius", listOf(anyway), resumed.onFix(Fix(at(5.0), 10.0, now, FixSource.GPS)).fired())
    }

    @Test
    fun aRevertedAlarmIsStoredAsARadiusAlarm() = runBlocking {
        val s = armed()
        s.onFix(Fix(at(-1.5), 10.0, 1_000, FixSource.GPS)) // 11.5 km out: outside the 10 km radius, so RADIUS at once
        val wallNow = System.currentTimeMillis()
        TripStore.save(context, TripRecords.toStored(s, wallNow, 2_000))
        val stored = TripStore.activeTrip(context)!!
        assertEquals("RADIUS", stored.alarms.first { it.id == "anyway" }.triggerMode)
        val (resumed, _) = TripSession.restore(tripId, TravelMode.RAIL, TripRecords.toStops(stored, wallNow, 9_000), 9_000, clock = clock)
        assertEquals(listOf(anyway), resumed.onFix(Fix(at(0.5), 10.0, 10_000, FixSource.GPS)).fired())
    }

    @Test
    fun theStartIntentCarriesTheTriggerModes() {
        val intent = TripService.startIntent(
            context,
            1.0,
            2.0,
            "Station",
            TravelMode.RAIL.name,
            doubleArrayOf(10_000.0, 2_000.0),
            triggerModes = listOf(AlarmTriggerMode.PENDING_ARRIVAL, AlarmTriggerMode.RADIUS),
        )
        assertEquals(AlarmTriggerMode.PENDING_ARRIVAL, TripService.triggerModeExtra(intent, 0))
        assertEquals(AlarmTriggerMode.RADIUS, TripService.triggerModeExtra(intent, 1))
        assertEquals("a missing entry is RADIUS", AlarmTriggerMode.RADIUS, TripService.triggerModeExtra(intent, 2))
        val old = TripService.startIntent(context, 1.0, 2.0, "Station", TravelMode.RAIL.name, doubleArrayOf(10_000.0))
        assertEquals(AlarmTriggerMode.RADIUS, TripService.triggerModeExtra(old, 0))
        assertEquals(AlarmTriggerMode.RADIUS, TripRecords.triggerMode("SOMETHING_ELSE"))
        assertEquals(AlarmTriggerMode.RADIUS, TripRecords.triggerMode(null))
    }
}
