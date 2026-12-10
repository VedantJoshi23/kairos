package io.github.vedantjoshi23.kairos.feature.trip.domain

import io.github.vedantjoshi23.kairos.core.kernel.AlarmId
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.core.kernel.TripId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * R4 "Arm anyway" (FEAT-ARRIVAL-ALARM §3, R4, R17; DIV-009 option (a)). An alarm armed inside
 * its radius is an ARRIVAL alarm: it fires at its stop's current arrival distance, recomputed
 * on every fix (so K1's raise applies on the next fix), and becomes a RADIUS alarm for good once
 * a fix puts the user more than max(10% of the radius, 200 m) outside it. R3 uses the arrival
 * distance for it. Stops lie on a north-south line through [base]; the user moves along it.
 * These tests start from an alarm already confirmed as ARRIVAL; how "Arm anyway" gets there
 * from PENDING_ARRIVAL is [ArmAnywayPendingTest].
 */
class ArmAnywayTest {
    private val base = LatLng(19.0760, 72.8777)
    private val trip = TripId("arm-anyway")
    private val a = AlarmId("a")

    private fun at(kmNorth: Double) = LatLng(base.lat + kmNorth / 111.195, base.lon)
    private fun fix(kmNorth: Double, t: Long) = Fix(at(kmNorth), 10.0, t, FixSource.GPS)

    /** A one-stop trip to a stop 10 km north, with [a] at [radiusM], armed as [trigger]. */
    private fun oneStop(mode: TravelMode, radiusM: Double, trigger: AlarmTriggerMode = AlarmTriggerMode.ARRIVAL) =
        TripSession.start(trip, Destination(at(10.0), "Station"), mode, listOf(a to radiusM), 0, triggerModes = mapOf(a to trigger)).first

    /** A fix [kmAway] south of the 10 km stop. */
    private fun away(kmAway: Double, t: Long) = fix(10.0 - kmAway, t)

    private fun List<TripEffect>.fired() = filterIsInstance<TripEffect.Publish>().map { it.event }.filterIsInstance<TripEvent.AlarmFired>().map { it.alarmId }
    private fun List<TripEffect>.raised() = filterIsInstance<TripEffect.Raise>().map { it.alert }
    private fun List<TripEffect>.lost() = raised().any { it.kind == AlertKind.LOCATION_LOST }

    // ---- Firing at the arrival distance ----

    @Test
    fun rail_armAnywayAt5kmInsideA10kmRadius_firesAtTheArrivalDistanceNotAtOnce() {
        val s = oneStop(TravelMode.RAIL, 10_000.0)
        assertEquals(AlarmTriggerMode.ARRIVAL, s.alarms.single().triggerMode)
        assertTrue(s.onFix(away(5.0, 1_000)).fired().isEmpty(), "no ring at 5 km")
        assertTrue(s.onFix(away(1.0, 2_000)).fired().isEmpty())
        assertTrue(s.onFix(away(0.51, 3_000)).fired().isEmpty(), "rail's arrival distance is 500 m")
        val ring = s.onFix(away(0.49, 4_000))
        assertEquals(listOf(a), ring.fired())
        // It is an arrival alarm: the same alert kind and content as any other.
        val alert = ring.raised().single()
        assertEquals(AlertKind.ARRIVAL, alert.kind)
        assertEquals(a, alert.alarmId)
        assertEquals(AlarmState.FIRED, s.alarms.single().state)
    }

    @Test
    fun walk_armAnywayAt5kmInsideA10kmRadius_firesAt100m() {
        val s = oneStop(TravelMode.WALK, 10_000.0)
        assertTrue(s.onFix(away(5.0, 1_000)).fired().isEmpty())
        assertTrue(s.onFix(away(0.49, 2_000)).fired().isEmpty(), "walking's arrival distance is 100 m, not rail's 500 m")
        assertTrue(s.onFix(away(0.11, 3_000)).fired().isEmpty())
        assertEquals(listOf(a), s.onFix(away(0.09, 4_000)).fired())
    }

    @Test
    fun theArrivalDistanceIsTheSmallestActiveRadiusWhenThatIsSmaller() {
        // Rail, a 300 m radius armed at 250 m: R17 is min(500, 300) = 300 m, as the R4 dialog
        // says, so it fires on the first fix inside the radius.
        val s = oneStop(TravelMode.RAIL, 300.0)
        assertEquals(300.0, s.arrivalDistanceM)
        assertEquals(listOf(a), s.onFix(away(0.25, 1_000)).fired())
    }

    @Test
    fun aRadiusAlarmInsideItsRadiusStillFiresAtOnce() {
        val s = oneStop(TravelMode.RAIL, 10_000.0, AlarmTriggerMode.RADIUS)
        assertEquals(listOf(a), s.onFix(away(5.0, 1_000)).fired())
    }

    // ---- K1: a raised arrival distance applies on the next fix ----

    @Test
    fun k1_walkToRailAt300m_firesAnArrivalAlarmOnTheNextFix() {
        val s = oneStop(TravelMode.WALK, 2_000.0)
        assertTrue(s.onFix(away(0.3, 1_000)).fired().isEmpty(), "walking: 300 m is outside the 100 m arrival distance")
        assertTrue(s.changeTripMode(TravelMode.RAIL).isEmpty())
        assertEquals(500.0, s.arrivalDistanceM)
        val next = s.onFix(away(0.3, 2_000))
        assertEquals(listOf(a), next.fired())
        assertEquals(AlertKind.ARRIVAL, next.raised().single().kind)
    }

    @Test
    fun railToWalk_keepsRailsArrivalDistanceForAnArrivalAlarm() {
        val s = oneStop(TravelMode.RAIL, 2_000.0)
        s.onFix(away(1.0, 1_000))
        s.changeTripMode(TravelMode.WALK)
        assertEquals(listOf(a), s.onFix(away(0.4, 2_000)).fired(), "never later than before the change (Invariant 18)")
    }

    // ---- Revert to radius: only ever earlier ----

    @Test
    fun leavingTheRadiusPastTheMarginRevertsForGood_andReEntryFiresAtTheRadius() {
        val s = oneStop(TravelMode.RAIL, 10_000.0)
        s.onFix(away(5.0, 1_000))
        // Within the margin (max(1 km, 200 m) = 1 km past 10 km): still an arrival alarm.
        assertTrue(s.onFix(away(10.9, 2_000)).fired().isEmpty())
        assertEquals(AlarmTriggerMode.ARRIVAL, s.alarms.single().triggerMode)
        assertTrue(s.onFix(away(9.0, 3_000)).fired().isEmpty(), "inside again, but not yet at 500 m")
        // Past the margin: a radius alarm from now on.
        assertTrue(s.onFix(away(11.1, 4_000)).fired().isEmpty())
        assertEquals(AlarmTriggerMode.RADIUS, s.alarms.single().triggerMode)
        assertTrue(s.onFix(away(10.5, 5_000)).fired().isEmpty(), "outside the radius")
        assertEquals(listOf(a), s.onFix(away(9.9, 6_000)).fired(), "fires on re-entering the radius")
    }

    @Test
    fun aRevertedAlarmNeverBecomesAnArrivalAlarmAgain() {
        val s = oneStop(TravelMode.WALK, 1_000.0)
        s.onFix(away(1.3, 1_000)) // 1 km + max(100 m, 200 m) = 1.2 km: reverts
        assertEquals(AlarmTriggerMode.RADIUS, s.alarms.single().triggerMode)
        assertEquals(listOf(a), s.onFix(away(0.9, 2_000)).fired())
    }

    @Test
    fun theRevertMarginIsTenPercentOfTheRadiusButAtLeast200m() {
        assertEquals(1_000.0, TriggerPolicy.revertMarginM(10_000.0))
        assertEquals(200.0, TriggerPolicy.revertMarginM(1_000.0))
        assertEquals(200.0, TriggerPolicy.revertMarginM(2_000.0))
        val arrival = Alarm(a, 1_000.0, triggerMode = AlarmTriggerMode.ARRIVAL)
        assertFalse(TriggerPolicy.revertsToRadius(arrival, 1_200.0))
        assertTrue(TriggerPolicy.revertsToRadius(arrival, 1_200.1))
        assertFalse(TriggerPolicy.revertsToRadius(arrival.copy(triggerMode = AlarmTriggerMode.RADIUS), 5_000.0))
        assertEquals(1_000.0, TriggerPolicy.triggerDistanceM(arrival.copy(triggerMode = AlarmTriggerMode.RADIUS), 100.0))
        assertEquals(100.0, TriggerPolicy.triggerDistanceM(arrival, 100.0))
    }

    @Test
    fun onlyArmedAlarmsRevert() {
        val s = oneStop(TravelMode.RAIL, 10_000.0)
        s.onFix(away(0.4, 1_000)) // fires
        s.snooze(a, 2_000)
        s.onFix(away(12.0, 3_000)) // far out while snoozed: nothing to revert
        assertEquals(AlarmTriggerMode.ARRIVAL, s.alarms.single().triggerMode)
        // Snooze re-rings regardless of distance (Invariant 12).
        val reRing = s.onTick(2_000 + TripSession.SNOOZE_MS)
        assertEquals(listOf(a), reRing.fired())
        assertEquals(AlertKind.ARRIVAL, reRing.raised().single().kind)
    }

    // ---- R3 uses the arrival distance for an arrival alarm ----

    @Test
    fun r3_anArrivalAlarmInsideItsRadiusUsesTheArrivalDistance() {
        // 6 km out, inside the 10 km radius: the arrival alarm waits for 100 m.
        val arrival = oneStop(TravelMode.WALK, 10_000.0)
        assertTrue(arrival.onFix(away(6.0, 1_000)).fired().isEmpty())
        // A radius alarm with the same radius uses the radius after the grace period.
        val control = oneStop(TravelMode.WALK, 10_000.0, AlarmTriggerMode.RADIUS)
        control.onFix(away(10.1, 1_000)) // just outside, so it stays armed
        assertTrue(control.onTick(1_000 + TripSession.LOCATION_LOSS_GRACE_MS + 1_000).lost(), "10.1 km - 2.5 m/s x 91 s is inside 10 km")
        // The arrival alarm: 6 km - 2.5 m/s x 91 s is far from the 100 m arrival distance.
        assertFalse(arrival.onTick(1_000 + TripSession.LOCATION_LOSS_GRACE_MS + 1_000).lost())
        // Once walking could have covered the 5.9 km to 100 m (2 360 s), R3 rings.
        assertFalse(arrival.onTick(1_000 + 2_350_000).lost())
        assertTrue(arrival.onTick(1_000 + 2_361_000).lost())
    }

    @Test
    fun r3_aRadiusAlarmAtAnotherStopKeepsItsRadius() {
        val plan = listOf(
            StopPlan(StopId("A"), "A", at(20.0), listOf(AlarmPlan(AlarmId("A0"), 10_000.0))),
            StopPlan(StopId("B"), "B", at(3.0), listOf(AlarmPlan(AlarmId("B0"), 5_000.0, triggerMode = AlarmTriggerMode.ARRIVAL))),
        )
        val s = TripSession.start(trip, TravelMode.WALK, plan, 0).first
        s.onFix(fix(0.0, 1_000)) // A 20 km away, B 3 km (inside B's radius, an arrival alarm)
        // Walking 91 s brings neither A's 10 km radius nor B's 100 m arrival distance into reach.
        assertFalse(s.onTick(92_000).lost())
        val near = s.onTick(1_000 + 1_200_000) // 3 km at 2.5 m/s: B's 100 m in 1 160 s
        assertTrue(near.lost())
        assertEquals(StopId("B"), near.raised().single { it.kind == AlertKind.LOCATION_LOST }.stopId)
    }

    // ---- Restart and resume keep the mode ----

    @Test
    fun aRestoredArrivalAlarmStillWaitsForTheArrivalDistance() {
        val s = oneStop(TravelMode.RAIL, 10_000.0)
        s.onFix(away(5.0, 1_000))
        val (resumed, effects) = TripSession.restore(trip, TravelMode.RAIL, s.stops, 50_000, s.r3SpeedCapMps)
        assertTrue(effects.raised().isEmpty())
        assertEquals(AlarmTriggerMode.ARRIVAL, resumed.alarms.single().triggerMode)
        assertTrue(resumed.onFix(away(4.0, 51_000)).fired().isEmpty())
        assertEquals(listOf(a), resumed.onFix(away(0.4, 52_000)).fired())
    }

    @Test
    fun theBootRecordListsTriggerModesOnlyWithAnArrivalAlarm() {
        val radius = oneStop(TravelMode.RAIL, 10_000.0, AlarmTriggerMode.RADIUS)
        assertTrue(radius.bootRecord(null).alarmTriggerModes.isEmpty())
        val (s, _) = TripSession.start(
            trip,
            Destination(at(10.0), "Station"),
            TravelMode.RAIL,
            listOf(a to 10_000.0, AlarmId("b") to 2_000.0),
            0,
            triggerModes = mapOf(a to AlarmTriggerMode.ARRIVAL),
        )
        val record = s.bootRecord(null)
        assertEquals(listOf("ARMED", "ARMED"), record.alarmStates)
        assertEquals(listOf("ARRIVAL", "RADIUS"), record.alarmTriggerModes)
    }

    // ---- Multi-stop: an arrival alarm at B leaves A's radius alarms alone ----

    @Test
    fun anArrivalAlarmAtBDoesNotAffectARadiusAlarmsAtA() {
        fun plan(bTrigger: AlarmTriggerMode) = listOf(
            StopPlan(StopId("A"), "A", at(3.0), listOf(AlarmPlan(AlarmId("A0"), 2_000.0), AlarmPlan(AlarmId("A1"), 500.0))),
            StopPlan(StopId("B"), "B", at(8.0), listOf(AlarmPlan(AlarmId("B0"), 10_000.0, triggerMode = bTrigger))),
        )
        val s = TripSession.start(trip, TravelMode.RAIL, plan(AlarmTriggerMode.ARRIVAL), 0).first
        val control = TripSession.start(trip, TravelMode.RAIL, plan(AlarmTriggerMode.RADIUS), 0).first
        val path = listOf(0.0, 1.5, 2.8, 5.0, 7.6)
        val firedA = mutableListOf<List<AlarmId>>()
        val firedAControl = mutableListOf<List<AlarmId>>()
        val firedB = mutableListOf<List<AlarmId>>()
        path.forEachIndexed { i, km ->
            val t = 1_000L * (i + 1)
            val fired = s.onFix(fix(km, t)).fired()
            firedA.add(fired.filter { it.value.startsWith("A") })
            firedB.add(fired.filter { it.value.startsWith("B") })
            firedAControl.add(control.onFix(fix(km, t)).fired().filter { it.value.startsWith("A") })
        }
        val none = emptyList<AlarmId>()
        assertEquals(firedAControl, firedA)
        assertEquals(listOf(none, listOf(AlarmId("A0")), listOf(AlarmId("A1")), none, none), firedA)
        // B waited for rail's 500 m: 400 m away at the last fix.
        assertEquals(listOf(none, none, none, none, listOf(AlarmId("B0"))), firedB)
    }

    @Test
    fun alarmsAddedMidTripCarryTheirTriggerMode() {
        val s = TripSession.start(
            trip,
            TravelMode.RAIL,
            listOf(StopPlan(StopId("A"), "A", at(10.0), listOf(AlarmPlan(AlarmId("A0"), 1_000.0)))),
            0,
        ).first
        s.addAlarm(AlarmId("first"), 10_000.0, triggerMode = AlarmTriggerMode.ARRIVAL)
        s.addAlarm(StopId("A"), AlarmId("perStop"), 8_000.0, AlarmContent(), 10, AlarmTriggerMode.ARRIVAL)
        s.addStop(StopPlan(StopId("B"), "B", at(4.0), listOf(AlarmPlan(AlarmId("B0"), 5_000.0, triggerMode = AlarmTriggerMode.ARRIVAL))), 20)
        assertEquals(
            mapOf("A0" to AlarmTriggerMode.RADIUS, "first" to AlarmTriggerMode.ARRIVAL, "perStop" to AlarmTriggerMode.ARRIVAL, "B0" to AlarmTriggerMode.ARRIVAL),
            s.alarms.associate { it.id.value to it.triggerMode },
        )
        // At 5 km from A (inside 8 and 10 km) and 1 km from B: nothing rings yet.
        assertTrue(s.onFix(fix(5.0, 1_000)).fired().isEmpty())
    }

    @Test
    fun armAnywayMarksOnlyTheAlarmsAlreadyInside() {
        assertEquals(
            listOf(AlarmTriggerMode.PENDING_ARRIVAL, AlarmTriggerMode.RADIUS, AlarmTriggerMode.PENDING_ARRIVAL),
            ArrivalPolicy.triggerModesForArmAnyway(3_000.0, listOf(10_000.0, 2_000.0, 3_000.0)),
        )
        assertEquals(listOf(AlarmTriggerMode.RADIUS), ArrivalPolicy.triggerModesForArmAnyway(null, listOf(10_000.0)))
    }
}
