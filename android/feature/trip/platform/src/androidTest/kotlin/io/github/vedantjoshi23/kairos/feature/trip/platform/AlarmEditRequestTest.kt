package io.github.vedantjoshi23.kairos.feature.trip.platform

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.vedantjoshi23.kairos.core.kernel.AlarmId
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.core.kernel.TripId
import io.github.vedantjoshi23.kairos.feature.trip.data.TripStore
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmPlan
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmState
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopId
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopPlan
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import io.github.vedantjoshi23.kairos.feature.trip.domain.TripSession
import io.github.vedantjoshi23.kairos.feature.trip.platform.SafetyDevice.context
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The trip service's "Edit alarms" intent (DIV-025 items 2, 4 and 6): [AlarmEditRequest.run] is what the
 * service calls for ACTION_EDIT_ALARMS, so these cover accepted, refused and malformed intents, and a
 * stored trip in which a removed alarm does not come back.
 */
@RunWith(AndroidJUnit4::class)
class AlarmEditRequestTest {
    private val base = LatLng(51.5, -0.12)
    private val tripId = TripId("alarm-edit-request-test")

    private fun at(kmNorth: Double) = LatLng(base.lat + kmNorth / 111.195, base.lon)

    private fun session(): TripSession {
        val plan = listOf("A" to 0.0, "B" to 5.0).map { (name, km) ->
            StopPlan(StopId("stop-$name"), "Shop $name", at(km), listOf(AlarmPlan(AlarmId("$name-1"), 1_000.0), AlarmPlan(AlarmId("$name-2"), 3_000.0)))
        }
        return TripSession.start(tripId, TravelMode.WALK, plan, 0).first
    }

    private fun part(stop: String, ids: List<String>, radii: List<Double>) = AlarmEditPart(stop, ids, radii, ids.map { "RADIUS" })

    private fun radii(s: TripSession, stop: String) = s.stop(StopId(stop))!!.alarms.map { it.radiusM }

    @After
    fun tearDown() = runBlocking {
        val s = session()
        s.end()
        TripStore.save(context, TripRecords.toStored(s, System.currentTimeMillis(), 0))
    }

    @Test
    fun anAcceptedSaveAcrossTwoStopsLandsWholeAndIsReported() {
        val s = session()
        val intent = AlarmEditRequest.intent(
            context,
            "req-1",
            listOf(part("stop-A", listOf("A-1", "A-2"), listOf(2_000.0, 3_000.0)), part("stop-B", listOf("B-1"), listOf(700.0))),
        )
        val result = AlarmEditRequest.run(s, intent, 10)
        assertEquals(AlarmEditResult("req-1", true, listOf("stop-A", "stop-B")), result)
        assertEquals(listOf(2_000.0, 3_000.0), radii(s, "stop-A"))
        assertEquals(listOf(700.0), radii(s, "stop-B")) // B-2 was left out: removed
    }

    @Test
    fun aRefusalInTheSecondStopChangesNeitherStopAndIsReportedRefused() {
        val s = session()
        val intent = AlarmEditRequest.intent(
            context,
            "req-2",
            listOf(part("stop-A", listOf("A-1"), listOf(2_000.0)), part("stop-B", listOf("B-1"), listOf(90_000.0))), // out of range
        )
        val result = AlarmEditRequest.run(s, intent, 10)
        assertEquals(AlarmEditResult("req-2", false, listOf("stop-A", "stop-B")), result)
        assertEquals(listOf(1_000.0, 3_000.0), radii(s, "stop-A"))
        assertEquals(listOf(1_000.0, 3_000.0), radii(s, "stop-B"))
    }

    @Test
    fun aSaveThatLeavesAStopWithNoAlarmIsRefused() {
        val s = session()
        val result = AlarmEditRequest.run(s, AlarmEditRequest.intent(context, "req-3", listOf(part("stop-A", emptyList(), emptyList()))), 10)
        // No entries at all is malformed; either way nothing changes and a result is reported.
        assertEquals(false, result!!.accepted)
        assertEquals(listOf(1_000.0, 3_000.0), radii(s, "stop-A"))
    }

    @Test
    fun aMalformedIntentIsRefusedAndNeverThrows() {
        val s = session()
        val ok = AlarmEditRequest.intent(context, "req-4", listOf(part("stop-A", listOf("A-1"), listOf(2_000.0))))
        // Arrays of different lengths.
        val skewed = ok.putExtra(TripService.EXTRA_RADII, doubleArrayOf(1.0, 2.0))
        assertEquals(AlarmEditResult("req-4", false, listOf("stop-A")), AlarmEditRequest.run(s, skewed, 10))
        // Missing arrays.
        val bare = Intent(context, TripService::class.java).setAction(TripService.ACTION_EDIT_ALARMS)
            .putExtra(TripService.EXTRA_REQUEST, "req-5")
        assertEquals(AlarmEditResult("req-5", false, emptyList()), AlarmEditRequest.run(s, bare, 10))
        assertEquals(listOf(1_000.0, 3_000.0), radii(s, "stop-A"))
    }

    @Test
    fun anIntentWithoutARequestIdIsStillAppliedWhenValidButReportsNothing() {
        val s = session()
        val intent = AlarmEditRequest.intent(context, "x", listOf(part("stop-A", listOf("A-1"), listOf(2_000.0))))
        intent.removeExtra(TripService.EXTRA_REQUEST)
        assertNull(AlarmEditRequest.run(s, intent, 10))
        assertEquals(listOf(2_000.0), radii(s, "stop-A"))
    }

    @Test
    fun aRemovedAlarmDoesNotComeBackFromTheDatabase() = runBlocking {
        val s = session()
        val intent = AlarmEditRequest.intent(context, "req-6", listOf(part("stop-A", listOf("A-1"), listOf(2_500.0))))
        assertNotNull(AlarmEditRequest.run(s, intent, 10))
        val wallNow = System.currentTimeMillis()
        TripStore.save(context, TripRecords.toStored(s, wallNow, 20))

        val stored = TripStore.activeTrip(context)!!
        val stops = TripRecords.toStops(stored, wallNow, 50_000)
        val (restored, _) = TripSession.restore(tripId, TravelMode.WALK, stops, 50_000)
        val alarms = restored.stop(StopId("stop-A"))!!.alarms
        assertEquals(listOf("A-1"), alarms.map { it.id.value })
        assertEquals(listOf(2_500.0), alarms.map { it.radiusM })
        assertEquals(AlarmState.ARMED, alarms.single().state)
        assertEquals(listOf(1_000.0, 3_000.0), restored.stop(StopId("stop-B"))!!.alarms.map { it.radiusM })
    }
}
