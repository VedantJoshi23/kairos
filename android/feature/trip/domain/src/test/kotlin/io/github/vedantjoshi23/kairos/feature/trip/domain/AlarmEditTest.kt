package io.github.vedantjoshi23.kairos.feature.trip.domain

import io.github.vedantjoshi23.kairos.core.kernel.AlarmId
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.core.kernel.TripId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Edit alarms during a trip (UX-15; FEAT-ARRIVAL-ALARM §3 "added, edited and removed before and
 * during the trip"; Law 1): an edit is atomic, never leaves a stop with no active alarm, and never
 * touches an alarm that is ringing, snoozed or dismissed. Stops lie on a north-south line.
 */
class AlarmEditTest {
    private val base = LatLng(19.0760, 72.8777)
    private val trip = TripId("edit")

    private fun at(kmNorth: Double) = LatLng(base.lat + kmNorth / 111.195, base.lon)
    private fun fix(kmNorth: Double, t: Long) = Fix(at(kmNorth), 10.0, t, FixSource.GPS)

    private fun stop(name: String, kmNorth: Double, vararg radiiM: Double) = StopPlan(
        id = StopId(name),
        name = name,
        position = at(kmNorth),
        alarms = radiiM.mapIndexed { i, r -> AlarmPlan(AlarmId("$name$i"), r) },
    )

    private fun start(vararg stops: StopPlan) = TripSession.start(trip, TravelMode.WALK, stops.toList(), 0).first

    private fun List<TripEffect>.firedIds() = filterIsInstance<TripEffect.Publish>().map { it.event }.filterIsInstance<TripEvent.AlarmFired>().map { it.alarmId.value }

    private fun radii(s: TripSession, stop: String) = s.stop(StopId(stop))!!.alarms.map { it.radiusM }

    @Test fun aChangedRadiusKeepsTheAlarmAndRingsAtTheNewDistance() {
        val s = start(stop("A", 10.0, 1_000.0, 300.0))
        s.editAlarms(StopId("A"), listOf(AlarmEdit(AlarmId("A0"), 3_000.0), AlarmEdit(AlarmId("A1"), 300.0)), 10)
        assertEquals(listOf(3_000.0, 300.0), radii(s, "A"))
        // 1.5 km from a 3 km alarm that was a 1 km alarm: it now rings, and the 300 m one does not.
        assertEquals(listOf("A0"), s.onFix(fix(8.5, 100)).firedIds())
    }

    @Test fun anAddedAlarmIsArmedAndRingsAndTheOthersAreUntouched() {
        val s = start(stop("A", 10.0, 1_000.0), stop("B", 30.0, 500.0))
        s.editAlarms(StopId("A"), listOf(AlarmEdit(AlarmId("A0"), 1_000.0), AlarmEdit(AlarmId("new"), 4_000.0)), 10)
        assertEquals(listOf(1_000.0, 4_000.0), radii(s, "A"))
        assertEquals(listOf(500.0), radii(s, "B"))
        assertEquals(listOf("new"), s.onFix(fix(6.5, 100)).firedIds())
    }

    @Test fun aRemovedAlarmNeverRingsAndTheTripStaysArmed() {
        val s = start(stop("A", 10.0, 1_000.0, 5_000.0))
        s.editAlarms(StopId("A"), listOf(AlarmEdit(AlarmId("A0"), 1_000.0)), 10)
        assertEquals(listOf(1_000.0), radii(s, "A"))
        assertTrue(s.onFix(fix(6.0, 100)).firedIds().isEmpty())
        assertTrue(s.hasActiveAlarm)
        assertFalse(s.ended)
    }

    @Test fun theLastActiveAlarmOfAStopCannotBeRemovedAndNothingChanges() {
        val s = start(stop("A", 10.0, 1_000.0), stop("B", 30.0, 500.0))
        assertFailsWith<IllegalArgumentException> { s.editAlarms(StopId("A"), emptyList(), 10) }
        assertEquals(listOf(1_000.0), radii(s, "A"))
        // The same for a mix that is refused part way: the valid part is not applied either.
        assertFailsWith<IllegalArgumentException> {
            s.editAlarms(StopId("A"), listOf(AlarmEdit(AlarmId("A0"), 2_000.0), AlarmEdit(AlarmId("bad"), 10.0)), 10)
        }
        assertEquals(listOf(1_000.0), radii(s, "A"))
        assertFalse(s.ended)
    }

    @Test fun aSnoozedOrRingingAlarmIsNotEditableButCountsAsKept() {
        val s = start(stop("A", 10.0, 1_000.0, 5_000.0))
        s.onFix(fix(8.0, 100)) // 5 km alarm rings
        assertFailsWith<IllegalArgumentException> { s.editAlarms(StopId("A"), listOf(AlarmEdit(AlarmId("A1"), 9_000.0)), 200) }
        assertFailsWith<IllegalArgumentException> { s.editAlarms(StopId("A"), listOf(AlarmEdit(AlarmId("A0"), 1_000.0), AlarmEdit(AlarmId("A1"), 9_000.0)), 200) }
        // Removing the armed one leaves the ringing alarm: the stop still has an active alarm.
        s.editAlarms(StopId("A"), emptyList(), 300)
        assertEquals(listOf(5_000.0), radii(s, "A"))
        assertEquals(AlarmState.FIRED, s.stop(StopId("A"))!!.alarms.single().state)
        assertTrue(s.hasActiveAlarm)
    }

    @Test fun theCapIsThreeActiveAlarmsAndADismissedOneFreesItsSlot() {
        val s = start(stop("A", 10.0, 1_000.0, 2_000.0, 3_000.0))
        assertFailsWith<IllegalArgumentException> {
            s.editAlarms(StopId("A"), listOf(1_000.0, 2_000.0, 3_000.0, 4_000.0).mapIndexed { i, r -> AlarmEdit(AlarmId(if (i < 3) "A$i" else "new"), r) }, 10)
        }
        s.onFix(fix(7.5, 100)) // 3 km rings
        s.dismiss(AlarmId("A2"), 150)
        s.editAlarms(StopId("A"), listOf(AlarmEdit(AlarmId("A0"), 1_000.0), AlarmEdit(AlarmId("A1"), 2_000.0), AlarmEdit(AlarmId("new"), 4_000.0)), 200)
        assertEquals(listOf(1_000.0, 2_000.0, 3_000.0, 4_000.0), radii(s, "A"))
    }

    @Test fun refusedEditsChangeNothing() {
        val s = start(stop("A", 10.0, 1_000.0), stop("B", 30.0, 500.0))
        val edit = listOf(AlarmEdit(AlarmId("A0"), 1_000.0))
        assertFailsWith<IllegalArgumentException> { s.editAlarms(StopId("nope"), edit, 10) }
        assertFailsWith<IllegalArgumentException> { s.editAlarms(StopId("A"), edit + edit, 10) } // duplicate id
        assertFailsWith<IllegalArgumentException> { s.editAlarms(StopId("A"), listOf(AlarmEdit(AlarmId("B0"), 700.0)), 10) } // another stop's alarm
        assertFailsWith<IllegalArgumentException> { s.editAlarms(StopId("A"), listOf(AlarmEdit(AlarmId("A0"), 60_000.0)), 10) } // out of range
        assertEquals(listOf(1_000.0), radii(s, "A"))
        assertEquals(listOf(500.0), radii(s, "B"))
    }

    @Test fun aDoneStopAndAnEndedTripCannotBeEdited() {
        val s = start(stop("A", 0.0, 300.0), stop("B", 5.0, 300.0))
        s.markStopDone(StopId("A"), 100)
        assertFailsWith<IllegalArgumentException> { s.editAlarms(StopId("A"), listOf(AlarmEdit(AlarmId("late"), 800.0)), 200) }
        s.end()
        assertTrue(s.editAlarms(StopId("B"), listOf(AlarmEdit(AlarmId("B0"), 900.0)), 300).isEmpty())
        assertEquals(listOf(300.0), radii(s, "B"))
    }

    @Test fun anUnchangedAlarmKeepsItsTriggerModeAndAMovedOneTakesTheEditsMode() {
        val s = start(stop("A", 0.2, 1_000.0, 5_000.0).let { it.copy(alarms = it.alarms.map { a -> a.copy(triggerMode = AlarmTriggerMode.PENDING_ARRIVAL) }) })
        s.editAlarms(StopId("A"), listOf(AlarmEdit(AlarmId("A0"), 1_000.0), AlarmEdit(AlarmId("A1"), 6_000.0, AlarmTriggerMode.RADIUS)), 10)
        val alarms = s.stop(StopId("A"))!!.alarms
        assertEquals(AlarmTriggerMode.PENDING_ARRIVAL, alarms[0].triggerMode)
        assertEquals(AlarmTriggerMode.RADIUS, alarms[1].triggerMode)
        // An alarm armed inside its radius through the R4 dialog starts pending, like at arming.
        s.editAlarms(StopId("A"), listOf(AlarmEdit(AlarmId("A0"), 1_000.0), AlarmEdit(AlarmId("A1"), 6_000.0), AlarmEdit(AlarmId("in"), 800.0, AlarmTriggerMode.PENDING_ARRIVAL)), 20)
        assertEquals(AlarmTriggerMode.PENDING_ARRIVAL, s.stop(StopId("A"))!!.alarms.last().triggerMode)
    }

    @Test fun anEditCountsAsProgressOnAnErrandTrip() {
        val s = start(stop("A", 10.0, 1_000.0), stop("B", 30.0, 500.0))
        val before = s.lastProgressElapsedMs
        s.editAlarms(StopId("A"), listOf(AlarmEdit(AlarmId("A0"), 2_000.0)), 5_000)
        assertTrue(s.lastProgressElapsedMs > before)
    }

    @Test fun aSaveAcrossStopsLandsWholeOrNotAtAll() {
        val s = start(stop("A", 10.0, 1_000.0), stop("B", 30.0, 500.0))
        s.editAlarms(listOf(StopId("A") to listOf(AlarmEdit(AlarmId("A0"), 2_000.0)), StopId("B") to listOf(AlarmEdit(AlarmId("B0"), 900.0))), 10)
        assertEquals(listOf(2_000.0), radii(s, "A"))
        assertEquals(listOf(900.0), radii(s, "B"))
    }

    @Test fun aRefusalInTheSecondStopLeavesTheFirstUntouched() {
        val s = start(stop("A", 10.0, 1_000.0), stop("B", 30.0, 500.0))
        val before = s.lastProgressElapsedMs
        assertFailsWith<IllegalArgumentException> {
            s.editAlarms(
                listOf(
                    StopId("A") to listOf(AlarmEdit(AlarmId("A0"), 2_000.0), AlarmEdit(AlarmId("added"), 3_000.0)),
                    StopId("B") to listOf(AlarmEdit(AlarmId("B0"), 60_000.0)), // out of range
                ),
                50,
            )
        }
        assertEquals(listOf(1_000.0), radii(s, "A"))
        assertEquals(listOf(500.0), radii(s, "B"))
        assertEquals(before, s.lastProgressElapsedMs)
        // Nothing is left half applied: the trip still rings as armed.
        assertEquals(listOf("A0"), s.onFix(fix(10.0, 100)).firedIds())
    }

    @Test fun aMultiStopSaveRefusesDuplicatesAndAnEmptyList() {
        val s = start(stop("A", 10.0, 1_000.0), stop("B", 30.0, 500.0))
        assertFailsWith<IllegalArgumentException> { s.editAlarms(emptyList<Pair<StopId, List<AlarmEdit>>>(), 10) }
        assertFailsWith<IllegalArgumentException> {
            s.editAlarms(listOf(StopId("A") to listOf(AlarmEdit(AlarmId("x"), 700.0)), StopId("B") to listOf(AlarmEdit(AlarmId("x"), 700.0))), 10)
        }
        assertFailsWith<IllegalArgumentException> {
            s.editAlarms(listOf(StopId("A") to listOf(AlarmEdit(AlarmId("A0"), 700.0)), StopId("A") to listOf(AlarmEdit(AlarmId("A0"), 800.0))), 10)
        }
        assertEquals(listOf(1_000.0), radii(s, "A"))
    }
}
