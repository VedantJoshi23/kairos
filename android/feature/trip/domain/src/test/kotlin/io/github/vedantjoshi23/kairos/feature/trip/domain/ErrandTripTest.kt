package io.github.vedantjoshi23.kairos.feature.trip.domain

import io.github.vedantjoshi23.kairos.core.kernel.AlarmId
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.core.kernel.TripId
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The multi-stop engine (FEAT-ERRAND-TRIP; DOM-TRIP v1.2.0 Invariants 14, 15 and 17;
 * ADR-0011; R27). Stops lie on a north-south line through [base], so distances are easy
 * to read: `stop("A", 5.0)` is 5 km north.
 */
class ErrandTripTest {
    private val base = LatLng(19.0760, 72.8777)
    private val trip = TripId("errand")

    private fun at(kmNorth: Double) = LatLng(base.lat + kmNorth / 111.195, base.lon)
    private fun fix(kmNorth: Double, t: Long) = Fix(at(kmNorth), 10.0, t, FixSource.GPS)

    private fun stop(
        name: String,
        kmNorth: Double,
        vararg radiiM: Double,
        note: String? = null,
        items: List<String> = emptyList(),
    ) = StopPlan(
        id = StopId(name),
        name = name,
        position = at(kmNorth),
        alarms = radiiM.mapIndexed { i, r -> AlarmPlan(AlarmId("$name$i"), r) },
        note = note,
        items = items.mapIndexed { i, text -> ChecklistItem(ItemId("$name-item$i"), text) },
    )

    private fun start(vararg stops: StopPlan, mode: TravelMode = TravelMode.WALK) = TripSession.start(trip, mode, stops.toList(), 0).first

    private fun List<TripEffect>.events() = filterIsInstance<TripEffect.Publish>().map { it.event }
    private fun List<TripEffect>.raised() = filterIsInstance<TripEffect.Raise>().map { it.alert }
    private fun List<TripEffect>.cleared() = filterIsInstance<TripEffect.Clear>().map { it.alert }
    private fun List<TripEffect>.firedIds() = events().filterIsInstance<TripEvent.AlarmFired>().map { it.alarmId.value }

    /** A stand-in AlertPort: what is ringing right now, by identity, as the phone adapter keys it. */
    private class RingingPort : AlertPort {
        val ringing = LinkedHashSet<Alert>()
        override fun raise(alert: Alert) {
            ringing += alert
        }
        override fun clear(alert: Alert) {
            ringing -= alert
        }
        fun play(effects: List<TripEffect>) = effects.forEach {
            when (it) {
                is TripEffect.Raise -> raise(it.alert)
                is TripEffect.Clear -> clear(it.alert)
                is TripEffect.Publish -> Unit
            }
        }
    }

    // ---- Arming and per-stop firing (Invariants 1 and 14) ----

    @Test
    fun everyStopsAlarmsAreArmedAtOnceAndReachingCFirstRingsC() {
        val s = start(stop("A", 2.0, 300.0), stop("B", 5.0, 300.0), stop("C", 8.0, 300.0))
        assertEquals(listOf("ARMED", "ARMED", "ARMED"), s.alarms.map { it.state.name })
        val effects = s.onFix(fix(8.2, 1_000))
        assertEquals(listOf("C0"), effects.firedIds())
        val alert = effects.raised().single()
        assertEquals(StopId("C"), alert.stopId)
        assertEquals("300 m alarm · C", alert.ring?.title)
        assertEquals(StopId("C"), effects.events().filterIsInstance<TripEvent.AlarmFired>().single().stopId)
        assertEquals(listOf(StopState.PENDING, StopState.PENDING, StopState.ARRIVED), s.stops.map { it.state })
        assertEquals(1_000L, s.stop(StopId("C"))?.arrivedAtElapsedMs)
        // B is still armed and still fires later, whatever the order.
        assertEquals(listOf("B0"), s.onFix(fix(5.0, 2_000)).firedIds())
    }

    @Test
    fun eachAlarmUsesTheStraightLineDistanceToItsOwnStop() {
        val s = start(stop("A", 0.0, 1_000.0), stop("B", 3.0, 1_000.0))
        val effects = s.onFix(fix(-0.5, 1_000)) // 0.5 km from A, 3.5 km from B
        assertEquals(listOf("A0"), effects.firedIds())
        assertEquals(500.0, s.distanceToM(StopId("A"))!!, 1.0)
        assertEquals(3_500.0, s.distanceToM(StopId("B"))!!, 1.0)
        assertNull(s.distanceToM(StopId("nope")))
    }

    @Test
    fun theOrderShuffleNeverChangesWhatFiresOrWhen() {
        // FEAT-ERRAND-TRIP §3: "a test that shuffles the order and asserts identical firing".
        val plan = listOf(
            stop("A", 2.0, 300.0, 1_000.0),
            stop("B", 4.0, 500.0),
            stop("C", 6.0, 200.0, 2_000.0, 5_000.0),
            stop("D", 9.0, 800.0),
        )
        for (seed in 1..50) {
            val rnd = Random(seed)
            val fixed = TripSession.start(trip, TravelMode.ROAD, plan, 0).first
            val shuffled = TripSession.start(trip, TravelMode.ROAD, plan, 0).first
            var t = 0L
            repeat(60) { n ->
                t += 30_000
                // Both reorder at the same moments (a reorder is a user edit for R24); only the order differs.
                val order = shuffled.stops.filter { it.isLive }.map { it.id }.shuffled(rnd)
                shuffled.reorderStops(order, t)
                fixed.reorderStops(fixed.stops.filter { it.isLive }.map { it.id }, t)
                val f = fix(rnd.nextDouble() * 12.0 - 1.0, t)
                assertEquals(fixed.onFix(f), shuffled.onFix(f), "seed $seed fix $n")
                val tick = t + rnd.nextLong(0, TripSession.SNOOZE_MS * 2)
                assertEquals(fixed.onTick(tick), shuffled.onTick(tick), "seed $seed tick $n")
                val ringing = fixed.alarms.filter { it.state == AlarmState.FIRED }.map { it.id }
                if (ringing.isNotEmpty() && rnd.nextBoolean()) {
                    val id = ringing[rnd.nextInt(ringing.size)]
                    if (rnd.nextBoolean()) {
                        assertEquals(fixed.snooze(id, t), shuffled.snooze(id, t))
                    } else {
                        assertEquals(fixed.dismiss(id, t), shuffled.dismiss(id, t))
                    }
                }
                assertEquals(fixed.alarms, shuffled.alarms, "seed $seed step $n")
            }
        }
    }

    @Test
    fun aPlanInAnyOrderFiresTheSameAlarmsOnEveryFix() {
        val plan = listOf(stop("A", 1.0, 400.0), stop("B", 1.3, 400.0), stop("C", 3.0, 1_000.0), stop("D", 7.0, 200.0))
        val reference = TripSession.start(trip, TravelMode.CYCLE, plan, 0).first
        val others = (1..20).map { TripSession.start(trip, TravelMode.CYCLE, plan.shuffled(Random(it)), 0).first }
        var t = 0L
        for (km in listOf(10.0, 8.0, 6.9, 4.0, 3.5, 2.0, 1.2, 0.9, 0.0)) {
            t += 60_000
            val expected = reference.onFix(fix(km, t)).firedIds().sorted()
            others.forEach { assertEquals(expected, it.onFix(fix(km, t)).firedIds().sorted(), "at $km km") }
        }
        others.forEach { o -> assertEquals(reference.alarms.sortedBy { it.id.value }, o.alarms.sortedBy { it.id.value }) }
    }

    // ---- Concurrent alerts (Invariant 15) ----

    @Test
    fun twoNearbyStopsRingAsTwoAlertsAndEachIsDismissedSeparately() {
        // FEAT-ERRAND-TRIP §7: two stops 150 m apart with 300 m alarms.
        val s = start(stop("A", 0.0, 300.0), stop("B", 0.15, 300.0), stop("C", 3.0, 300.0))
        val port = RingingPort()
        val both = s.onFix(fix(0.075, 1_000))
        port.play(both)
        assertEquals(2, both.raised().size)
        assertEquals(setOf(StopId("A"), StopId("B")), both.raised().map { it.stopId }.toSet())
        assertNotEquals(both.raised()[0], both.raised()[1])
        assertEquals(2, port.ringing.size)

        // A third alarm that fires while two ring joins them; nothing is cleared.
        val third = s.onFix(fix(2.9, 2_000))
        port.play(third)
        assertTrue(third.cleared().isEmpty())
        assertEquals(3, port.ringing.size)

        // Dismissing A leaves B and C ringing; snoozing B leaves C ringing.
        port.play(s.dismiss(AlarmId("A0"), 3_000))
        assertEquals(setOf(AlarmId("B0"), AlarmId("C0")), port.ringing.map { it.alarmId }.toSet())
        port.play(s.snooze(AlarmId("B0"), 3_000))
        assertEquals(setOf(AlarmId("C0")), port.ringing.map { it.alarmId }.toSet())
        // The snooze re-rings B alongside C.
        port.play(s.onTick(3_000 + TripSession.SNOOZE_MS))
        assertEquals(setOf(AlarmId("B0"), AlarmId("C0")), port.ringing.map { it.alarmId }.toSet())
        assertFalse(s.ended)
    }

    @Test
    fun alarmsOfOneStopThatFireTogetherAreAlsoSeparateAlerts() {
        val s = start(stop("A", 0.0, 300.0, 1_000.0), stop("B", 5.0, 300.0))
        val effects = s.onFix(fix(0.1, 1_000))
        assertEquals(listOf("A0", "A1"), effects.firedIds())
        assertEquals(2, effects.raised().toSet().size)
    }

    // ---- Arrived, done and the end of the trip (R2) ----

    @Test
    fun theTripEndsWhenEveryAlarmOfEveryStopIsDismissedEvenWithUntickedItems() {
        val s = start(stop("A", 0.0, 300.0, items = listOf("milk", "eggs")), stop("B", 2.0, 300.0, items = listOf("stamps")))
        s.onFix(fix(0.0, 1_000))
        val first = s.dismiss(AlarmId("A0"), 2_000)
        assertFalse(s.ended)
        // A has unticked items, so it stays arrived; it never keeps the trip alive.
        assertTrue(first.events().none { it is TripEvent.StopDone })
        assertEquals(StopState.ARRIVED, s.stop(StopId("A"))?.state)
        s.onFix(fix(2.0, 3_000))
        val last = s.dismiss(AlarmId("B0"), 4_000)
        assertTrue(s.ended)
        assertTrue(TripEvent.TripEnded(trip) in last.events())
        assertEquals(3, s.stops.sumOf { it.uncheckedItems.size })
        assertFalse(s.bootRecord(null).armed)
        assertTrue(s.onFix(fix(0.0, 5_000)).isEmpty())
    }

    /** "End trip" from the card or the trip notification asks first while any alarm is armed or ringing. */
    @Test
    fun endTripAsksFirstWhileAnyStopHasAnActiveAlarm() {
        val s = start(stop("A", 0.0, 300.0), stop("B", 2.0, 300.0))
        assertTrue(s.endNeedsConfirmation) // both armed
        s.onFix(fix(0.0, 1_000))
        assertTrue(s.endNeedsConfirmation) // A rings, B armed
        s.dismiss(AlarmId("A0"), 2_000)
        assertTrue(s.endNeedsConfirmation) // B still armed
        s.removeStop(StopId("B"), 3_000)
        assertTrue(s.ended)
        assertFalse(s.endNeedsConfirmation)
        val t = start(stop("C", 0.0, 300.0))
        t.end()
        assertFalse(t.endNeedsConfirmation)
    }

    @Test
    fun dismissingTheLastAlarmOfAStopWithNothingLeftToGetMarksItDone() {
        val s = start(stop("A", 0.0, 300.0, 1_000.0, items = listOf("milk")), stop("B", 2.0, 300.0))
        s.onFix(fix(0.0, 1_000))
        s.setItemChecked(StopId("A"), ItemId("A-item0"), true, 1_500)
        assertTrue(s.dismiss(AlarmId("A0"), 2_000).events().none { it is TripEvent.StopDone })
        val done = s.dismiss(AlarmId("A1"), 2_500)
        assertEquals(TripEvent.StopDone(trip, StopId("A")), done.events().last())
        assertEquals(StopState.DONE, s.stop(StopId("A"))?.state)
        assertEquals(2_500L, s.stop(StopId("A"))?.doneAtElapsedMs)
        assertFalse(s.ended)
        assertEquals(StopId("B"), s.nextStop.id)
    }

    @Test
    fun doneHereDismissesTheStopsAlarmsAndEndsTheTripWithTheLastOne() {
        val s = start(stop("A", 0.0, 300.0, 2_000.0, items = listOf("milk")), stop("B", 4.0, 300.0))
        s.onFix(fix(1.5, 1_000)) // A1 (2 km) rings
        assertTrue(s.needsConfirmation(StopId("A")))
        val effects = s.markStopDone(StopId("A"), 2_000)
        assertEquals(setOf(AlarmId("A0"), AlarmId("A1")), effects.cleared().map { it.alarmId }.toSet())
        assertEquals(2, effects.events().count { it is TripEvent.AlarmDismissed })
        assertTrue(TripEvent.StopDone(trip, StopId("A")) in effects.events())
        assertFalse(s.needsConfirmation(StopId("A")))
        assertFalse(s.ended)
        assertTrue(s.markStopDone(StopId("A"), 2_500).isEmpty()) // already done
        val last = s.markStopDone(StopId("B"), 3_000)
        assertTrue(s.ended)
        assertTrue(TripEvent.TripEnded(trip) in last.events())
        assertTrue(s.markStopDone(StopId("B"), 3_500).isEmpty())
        assertTrue(s.markStopDone(StopId("nope"), 3_500).isEmpty())
    }

    @Test
    fun aDoneStopWithNoActiveAlarmCanStillBeMarkedDoneWithoutDismissingAnything() {
        val s = start(stop("A", 0.0, 300.0, items = listOf("milk")), stop("B", 4.0, 300.0))
        s.onFix(fix(0.0, 1_000))
        s.dismiss(AlarmId("A0"), 1_500) // items unticked: A stays arrived
        assertFalse(s.needsConfirmation(StopId("A")))
        val effects = s.markStopDone(StopId("A"), 2_000)
        assertEquals(listOf<TripEvent>(TripEvent.StopDone(trip, StopId("A"))), effects.events())
        assertFalse(s.ended)
    }

    @Test
    fun removingAStopWhileItRingsClearsOnlyItsAlertAndTheOthersKeepRinging() {
        val s = start(stop("A", 0.0, 300.0), stop("B", 0.15, 300.0), stop("C", 5.0, 300.0))
        val port = RingingPort()
        port.play(s.onFix(fix(0.075, 1_000)))
        val effects = s.removeStop(StopId("A"), 2_000)
        port.play(effects)
        assertEquals(listOf(AlarmId("A0")), effects.cleared().map { it.alarmId })
        assertEquals(TripEvent.StopRemoved(trip, StopId("A")), effects.events().last())
        assertEquals(setOf(AlarmId("B0")), port.ringing.map { it.alarmId }.toSet())
        assertEquals(StopState.REMOVED, s.stop(StopId("A"))?.state)
        assertEquals(listOf("B", "C", "A"), s.stops.map { it.id.value })
        // A removed stop is never evaluated again, and cannot be edited or removed twice.
        assertTrue(s.onFix(fix(0.0, 3_000)).firedIds().isEmpty())
        assertTrue(s.removeStop(StopId("A"), 3_000).isEmpty())
        assertTrue(s.editStop(StopId("A"), StopDetails("x", null, emptyList()), 3_000).isEmpty())
        assertFailsWith<IllegalArgumentException> { s.addAlarm(StopId("A"), AlarmId("late"), 500.0, AlarmContent(), 3_000) }
        assertFalse(s.ended)
    }

    @Test
    fun removingTheLastStopWithAnActiveAlarmEndsTheTrip() {
        val s = start(stop("A", 0.0, 300.0), stop("B", 2.0, 300.0))
        s.onFix(fix(0.0, 1_000))
        s.dismiss(AlarmId("A0"), 1_500)
        val effects = s.removeStop(StopId("B"), 2_000)
        assertTrue(s.ended)
        assertTrue(TripEvent.TripEnded(trip) in effects.events())
        assertTrue(s.removeStop(StopId("A"), 2_500).isEmpty())
    }

    @Test
    fun removingTheOnlyStopOfAOneStopTripIsEndTrip() {
        val (s, _) = TripSession.start(trip, Destination(at(0.0), "Home"), TravelMode.RAIL, listOf(AlarmId("w") to 1_000.0), 0)
        val effects = s.removeStop(TripSession.singleStopId(trip), 1_000)
        assertTrue(s.ended)
        assertEquals(TripEvent.TripEnded(trip), effects.events().last())
    }

    // ---- Edits during the trip ----

    @Test
    fun aStopAddedDuringTheTripIsArmedAtOnceAndFiresOnTheNextFix() {
        val s = start(stop("A", 5.0, 300.0))
        s.onFix(fix(0.0, 1_000))
        val added = s.addStop(stop("B", 0.1, 300.0), 2_000)
        assertEquals(listOf<TripEvent>(TripEvent.StopAdded(trip, StopId("B"))), added.events())
        assertEquals(2_000L, s.lastProgressElapsedMs)
        assertEquals(listOf("B0"), s.onFix(fix(0.0, 3_000)).firedIds())
        assertFailsWith<IllegalArgumentException> { s.addStop(stop("B", 1.0, 300.0), 4_000) } // duplicate stop
        assertFailsWith<IllegalArgumentException> { s.addStop(StopPlan(StopId("X"), "X", at(1.0), listOf(AlarmPlan(AlarmId("A0"), 300.0))), 4_000) }
        assertFailsWith<IllegalArgumentException> {
            s.addStop(StopPlan(StopId("Y"), "Y", at(1.0), listOf(AlarmPlan(AlarmId("y"), 300.0), AlarmPlan(AlarmId("y"), 400.0))), 4_000)
        }
    }

    @Test
    fun aTripHoldsAtMostTenStops() {
        val s = start(*(1..10).map { stop("S$it", it.toDouble(), 300.0) }.toTypedArray())
        assertFailsWith<IllegalArgumentException> { s.addStop(stop("S11", 11.0, 300.0), 1_000) }
        // A removed stop frees its place.
        s.removeStop(StopId("S1"), 1_000)
        assertEquals(1, s.addStop(stop("S11", 11.0, 300.0), 2_000).size)
        assertEquals("S11", s.stops[9].name)
    }

    @Test
    fun anEndedTripIgnoresEveryEdit() {
        val s = start(stop("A", 0.0, 300.0), stop("B", 1.0, 300.0))
        s.end()
        assertTrue(s.addStop(stop("C", 2.0, 300.0), 1_000).isEmpty())
        assertTrue(s.editStop(StopId("A"), StopDetails("x", null, emptyList()), 1_000).isEmpty())
        assertTrue(s.setItemChecked(StopId("A"), ItemId("x"), true, 1_000).isEmpty())
        assertTrue(s.reorderStops(listOf(StopId("B"), StopId("A")), 1_000).isEmpty())
        assertTrue(s.removeStop(StopId("A"), 1_000).isEmpty())
        assertTrue(s.addAlarm(StopId("A"), AlarmId("late"), 500.0, AlarmContent(), 1_000).isEmpty())
        assertEquals(2, s.stops.size)
        assertEquals("A", s.stops.first().name)
    }

    @Test
    fun editingAStopChangesItsTextButNeverItsAlarms() {
        val s = start(stop("A", 0.0, 300.0, note = "old"), stop("B", 1.0, 300.0))
        val alarmsBefore = s.alarms
        s.editStop(
            StopId("B"),
            StopDetails("  ", "  ", listOf(ChecklistItem(ItemId("i1"), "  bread  "), ChecklistItem(ItemId("i2"), "   "))),
            5_000,
        )
        val b = s.stop(StopId("B"))!!
        assertEquals("Stop 2", b.name) // a blank name is "Stop N"
        assertNull(b.note)
        assertEquals(listOf(ChecklistItem(ItemId("i1"), "bread")), b.items)
        assertEquals(alarmsBefore, s.alarms)
        assertEquals(5_000L, s.lastProgressElapsedMs)
        assertTrue(s.editStop(StopId("nope"), StopDetails("x", null, emptyList()), 6_000).isEmpty())
    }

    @Test
    fun itemsAreTickedOneByOneAndTheLastTickNeverMarksTheStopDone() {
        val s = start(stop("A", 0.0, 300.0, items = listOf("x", "y")), stop("B", 1.0, 300.0))
        s.setItemChecked(StopId("A"), ItemId("A-item0"), true, 1_000)
        s.setItemChecked(StopId("A"), ItemId("A-item1"), true, 2_000)
        assertEquals(listOf(true, true), s.stop(StopId("A"))!!.items.map { it.checked })
        assertEquals(StopState.PENDING, s.stop(StopId("A"))!!.state)
        s.setItemChecked(StopId("A"), ItemId("A-item1"), false, 3_000)
        assertEquals(listOf(ItemId("A-item1")), s.stop(StopId("A"))!!.uncheckedItems.map { it.id })
        assertTrue(s.setItemChecked(StopId("A"), ItemId("nope"), true, 4_000).isEmpty())
        assertTrue(s.setItemChecked(StopId("nope"), ItemId("A-item0"), true, 4_000).isEmpty())
        assertEquals(3_000L, s.lastProgressElapsedMs)
    }

    @Test
    fun reorderingSetsTheNextStopButNeverTheAlarms() {
        val s = start(stop("A", 0.0, 300.0), stop("B", 1.0, 300.0), stop("C", 2.0, 300.0))
        assertEquals(StopId("A"), s.nextStop.id)
        s.reorderStops(listOf(StopId("C"), StopId("A"), StopId("B")), 1_000)
        assertEquals(listOf("C", "A", "B"), s.stops.map { it.id.value })
        assertEquals(StopId("C"), s.nextStop.id)
        assertEquals(Destination(at(2.0), "C"), s.destination)
        assertFailsWith<IllegalArgumentException> { s.reorderStops(listOf(StopId("C"), StopId("A")), 2_000) }
        assertFailsWith<IllegalArgumentException> { s.reorderStops(listOf(StopId("C"), StopId("A"), StopId("A")), 2_000) }
        s.markStopDone(StopId("C"), 3_000)
        s.markStopDone(StopId("A"), 3_000)
        assertEquals(StopId("B"), s.nextStop.id)
        // Once every stop is done or removed, the next stop is the first in order.
        s.markStopDone(StopId("B"), 4_000)
        assertTrue(s.ended)
        assertEquals(StopId("C"), s.nextStop.id)
    }

    @Test
    fun alarmsAreAddedPerStopUpToThree() {
        val s = start(stop("A", 0.0, 300.0, 500.0), stop("B", 3.0, 300.0))
        assertTrue(s.addAlarm(StopId("A"), AlarmId("A2"), 800.0, AlarmContent.of("Third", null, null, VibrationPatternId.HEARTBEAT), 1_000).isEmpty())
        assertEquals(3, s.stop(StopId("A"))!!.alarms.size)
        assertFailsWith<IllegalArgumentException> { s.addAlarm(StopId("A"), AlarmId("A3"), 900.0, AlarmContent(), 1_000) }
        assertFailsWith<IllegalArgumentException> { s.addAlarm(StopId("B"), AlarmId("A2"), 900.0, AlarmContent(), 1_000) }
        assertFailsWith<IllegalArgumentException> { s.addAlarm(StopId("B"), AlarmId("B9"), 10.0, AlarmContent(), 1_000) }
        assertFailsWith<IllegalArgumentException> { s.addAlarm(StopId("nope"), AlarmId("B9"), 900.0, AlarmContent(), 1_000) }
        // The new alarm fires on the distance to its own stop.
        assertEquals(listOf("A2"), s.onFix(fix(0.7, 2_000)).firedIds())
    }

    // ---- R17, R3 and R24 per stop (R27) ----

    @Test
    fun r17_eachStopHasItsOwnArrivalDistanceAndReportsArrivalOnce() {
        val s = start(stop("A", 0.0, 300.0), stop("B", 3.0, 2_000.0), mode = TravelMode.ROAD)
        assertEquals(300.0, s.arrivalDistanceM(StopId("A")))
        assertEquals(500.0, s.arrivalDistanceM(StopId("B")))
        assertEquals(TravelMode.ROAD.arrivalDefaultM, s.arrivalDistanceM(StopId("nope")))
        val atB = s.onFix(fix(2.6, 1_000))
        assertEquals(StopId("B"), atB.events().filterIsInstance<TripEvent.ArrivalReached>().single().stopId)
        assertTrue(s.onFix(fix(2.8, 2_000)).events().none { it is TripEvent.ArrivalReached })
        val atA = s.onFix(fix(0.2, 3_000))
        assertEquals(StopId("A"), atA.events().filterIsInstance<TripEvent.ArrivalReached>().single().stopId)
    }

    @Test
    fun aStopIsArrivedByItsArrivalDistanceEvenWithoutAnAlarmFiring() {
        // B's only alarm was dismissed before arrival; reaching B still marks it arrived (display only).
        val s = start(stop("A", 5.0, 300.0), stop("B", 0.0, 300.0, items = listOf("x")))
        s.dismiss(AlarmId("B0"), 500)
        val effects = s.onFix(fix(0.05, 1_000))
        assertTrue(effects.firedIds().isEmpty())
        assertEquals(StopId("B"), effects.events().filterIsInstance<TripEvent.ArrivalReached>().single().stopId)
        assertEquals(StopState.ARRIVED, s.stop(StopId("B"))?.state)
        assertEquals(1_000L, s.lastProgressElapsedMs)
    }

    @Test
    fun r3_locationLossIsJudgedAgainstEveryArmedStopAndNamesTheNearest() {
        // By rail, 120 s without a fix covers 6 km: A (12 km) and B (14 km) fall inside their
        // 10 km radii, C (40 km) stays outside its 2 km one.
        for (plan in listOf(
            listOf(stop("A", 12.0, 10_000.0), stop("B", 14.0, 10_000.0), stop("C", 40.0, 2_000.0)),
            listOf(stop("C", 40.0, 2_000.0), stop("B", 14.0, 10_000.0), stop("A", 12.0, 10_000.0)),
        )) {
            val s = TripSession.start(trip, TravelMode.RAIL, plan, 0).first
            s.onFix(fix(0.0, 0))
            val effects = s.onTick(120_000)
            assertEquals(1, effects.raised().size, "one alert, never one per stop")
            assertEquals(StopId("A"), effects.raised().single().stopId)
            assertEquals(StopId("A"), effects.events().filterIsInstance<TripEvent.LocationLostNearDestination>().single().stopId)
            assertTrue(effects.raised().none { it.kind == AlertKind.ARRIVAL })
        }
    }

    @Test
    fun r3_stopsWithoutAnArmedAlarmAreNotCandidates() {
        val s = start(stop("A", 0.0, 1_000.0), stop("B", 3.0, 1_000.0), mode = TravelMode.WALK)
        s.onFix(fix(0.0, 0)) // A fires; only B is armed. Walking 2.5 m/s for 100 s covers 250 m.
        assertTrue(s.onTick(100_000).raised().none { it.kind == AlertKind.LOCATION_LOST })
    }

    @Test
    fun r3_withNoFixAtAllTheAlertNamesNoStop() {
        val s = start(stop("A", 50.0, 300.0), stop("B", 60.0, 300.0))
        val effects = s.onTick(TripSession.LOCATION_LOSS_GRACE_MS)
        assertNull(effects.raised().single().stopId)
    }

    @Test
    fun r3_aStopAddedSinceTheLastFixIsUncertainSoItAlerts() {
        val s = start(stop("A", 0.0, 300.0), mode = TravelMode.WALK)
        s.onFix(fix(0.0, 0)) // A fires; nothing armed until B and C are added
        s.addStop(stop("B", 30.0, 300.0), 1_000)
        s.addStop(stop("C", 40.0, 300.0), 1_000)
        val effects = s.onTick(TripSession.LOCATION_LOSS_GRACE_MS)
        assertEquals(StopId("B"), effects.raised().single { it.kind == AlertKind.LOCATION_LOST }.stopId)
    }

    @Test
    fun r24_progressTowardAnyStopWithAnActiveAlarmResetsTheTimer() {
        val s = start(stop("N", 10.0, 2_000.0), stop("S", -10.0, 2_000.0))
        s.onFix(fix(0.0, 0))
        s.onFix(fix(0.2, 1_000)) // 200 m closer to N, farther from S
        assertEquals(1_000L, s.lastProgressElapsedMs)
        s.onFix(fix(0.15, 2_000)) // 50 m back toward S: closer to neither progress point
        assertEquals(1_000L, s.lastProgressElapsedMs)
        s.onFix(fix(-0.15, 3_000)) // 150 m closer to S than its progress point (10 km)
        assertEquals(3_000L, s.lastProgressElapsedMs)
    }

    @Test
    fun r24_aStopWithNoActiveAlarmIsNotProgress() {
        val s = start(stop("N", 10.0, 2_000.0, items = listOf("x")), stop("S", -10.0, 2_000.0))
        s.onFix(fix(0.0, 0))
        s.dismiss(AlarmId("N0"), 1_000) // user edit: resets to 1 000
        assertEquals(1_000L, s.lastProgressElapsedMs)
        s.onFix(fix(1.0, 2_000)) // 1 km closer to N, but N has nothing armed
        assertEquals(1_000L, s.lastProgressElapsedMs)
        val stale = s.onTick(1_000 + TripSession.STALE_AFTER_MS)
        assertTrue(stale.raised().any { it.kind == AlertKind.STALE_TRIP_PROMPT })
        // An edit clears the prompt state, so a later stall prompts again.
        s.reorderStops(listOf(StopId("S"), StopId("N")), 2_000 + TripSession.STALE_AFTER_MS)
        assertTrue(s.onTick(2_000 + 2 * TripSession.STALE_AFTER_MS).raised().any { it.kind == AlertKind.STALE_TRIP_PROMPT })
    }

    @Test
    fun r24_aOneStopTripKeepsTheSingleDestinationTimer() {
        val (s, _) = TripSession.start(trip, Destination(at(10.0), "Home"), TravelMode.WALK, listOf(AlarmId("w") to 2_000.0), 0)
        s.onFix(fix(0.0, 0))
        s.editStop(TripSession.singleStopId(trip), StopDetails("Home", "note", emptyList()), 5_000)
        assertEquals(0L, s.lastProgressElapsedMs)
        assertFalse(s.isErrand)
    }

    // ---- Persistence views ----

    @Test
    fun theBootRecordNamesArmedStopsButHoldsNoNotesItemsOrAlarmNames() {
        val plan = (1..7).map { i ->
            StopPlan(
                StopId("S$i"),
                "Shop $i",
                at(i * 3.0),
                listOf(AlarmPlan(AlarmId("a$i"), 300.0, AlarmContent.of("SECRET-ALARM-$i", "SECRET-DESC-$i", null, VibrationPatternId.DEFAULT))),
                note = "SECRET-NOTE-$i",
                items = listOf(ChecklistItem(ItemId("i$i"), "SECRET-ITEM-$i")),
            )
        }
        val s = TripSession.start(trip, TravelMode.WALK, plan, 0).first
        s.onFix(fix(3.0, 1_000))
        s.dismiss(AlarmId("a1"), 2_000) // Shop 1 has no active alarm now
        val record = s.bootRecord(Heartbeat(1, 2, 3))
        assertTrue(record.armed)
        assertEquals(listOf("Shop 2", "Shop 3", "Shop 4", "Shop 5", "Shop 6"), record.armedStopLabels)
        assertEquals(6, record.armedStopCount)
        assertEquals("Shop 2", record.destinationLabel)
        val everything = record.toString() + record.armedStopLabels + record.destinationLabel + record.alarmStates
        assertFalse(everything.contains("SECRET"), everything)
        s.end()
        val ended = s.bootRecord(null)
        assertFalse(ended.armed)
        assertTrue(ended.armedStopLabels.isEmpty())
        assertEquals(0, ended.armedStopCount)
    }

    @Test
    fun aOneStopRecordIsTheSingleDestinationRecord() {
        val (s, _) = TripSession.start(trip, Destination(at(0.0), "Home"), TravelMode.WALK, listOf(AlarmId("w") to 2_000.0), 0)
        val record = s.bootRecord(null)
        assertEquals(TripBootRecord(trip.value, true, "Home", listOf("ARMED"), null), record)
    }

    @Test
    fun restoreBringsBackStopsTicksAndSnoozesAsFired() {
        val stops = listOf(
            Stop(
                StopId("A"),
                "A",
                at(0.0),
                listOf(Alarm(AlarmId("A0"), 300.0, AlarmState.SNOOZED, snoozeUntilElapsedMs = 9)),
                note = "n",
                items = listOf(ChecklistItem(ItemId("x"), "x", checked = true)),
                state = StopState.ARRIVED,
                arrivedAtElapsedMs = -5,
            ),
            Stop(StopId("B"), "B", at(2.0), listOf(Alarm(AlarmId("B0"), 300.0))),
            Stop(StopId("C"), "C", at(4.0), listOf(Alarm(AlarmId("C0"), 300.0, AlarmState.DISMISSED)), state = StopState.REMOVED),
        )
        val (s, effects) = TripSession.restore(trip, TravelMode.WALK, stops, 100)
        assertEquals(TripEvent.TripResumed(trip), effects.events().single())
        assertEquals(StopId("A"), effects.raised().single().stopId)
        assertEquals(AlarmState.FIRED, s.stop(StopId("A"))!!.alarms.single().state)
        assertTrue(s.stop(StopId("A"))!!.items.single().checked)
        assertEquals(listOf("A", "B", "C"), s.stops.map { it.id.value })
        // A was already arrived, so its arrival is not reported again.
        assertTrue(s.onFix(fix(0.0, 200)).events().none { it is TripEvent.ArrivalReached && it.stopId == StopId("A") })
        assertFailsWith<IllegalArgumentException> { TripSession.restore(trip, TravelMode.WALK, listOf(stops[2]), 0) }
    }

    // ---- Plan validation and text rules (FEAT-ERRAND-TRIP §3) ----

    @Test
    fun aPlanIsValidatedBeforeAnythingIsArmed() {
        fun bad(vararg plan: StopPlan) = assertFailsWith<IllegalArgumentException> { TripSession.start(trip, TravelMode.WALK, plan.toList(), 0) }
        bad()
        bad(*(1..11).map { stop("S$it", it.toDouble(), 300.0) }.toTypedArray())
        bad(stop("A", 0.0))
        bad(stop("A", 0.0, 300.0, 400.0, 500.0, 600.0))
        bad(stop("A", 0.0, 100.0))
        bad(stop("A", 0.0, 300.0), stop("A", 1.0, 300.0))
        bad(stop("A", 0.0, 300.0), StopPlan(StopId("B"), "B", at(1.0), listOf(AlarmPlan(AlarmId("A0"), 300.0))))
        bad(stop("A", 0.0, 300.0, items = (1..31).map { "item $it" }))
        bad(StopPlan(StopId("A"), "A", at(0.0), listOf(AlarmPlan(AlarmId("a"), 300.0)), items = listOf(ChecklistItem(ItemId("i"), "x"), ChecklistItem(ItemId("i"), "y"))))
        val (s, effects) = TripSession.start(trip, TravelMode.WALK, listOf(stop("A", 0.0, 300.0, 400.0, 500.0)), 0)
        assertEquals(listOf<TripEvent>(TripEvent.TripStarted(trip)), effects.events())
        assertFalse(s.isErrand)
    }

    @Test
    fun stopTextIsNormalised() {
        val plan = StopPlan(
            StopId("A"),
            "  " + "n".repeat(70) + "  ",
            at(0.0),
            listOf(AlarmPlan(AlarmId("a"), 300.0)),
            note = " " + "x".repeat(600),
            items = listOf(ChecklistItem(ItemId("i"), "y".repeat(90))),
        )
        val unnamed = StopPlan(StopId("B"), null, at(1.0), listOf(AlarmPlan(AlarmId("b"), 300.0)), note = "   ")
        val s = TripSession.start(trip, TravelMode.WALK, listOf(plan, unnamed), 0).first
        val a = s.stop(StopId("A"))!!
        assertEquals(StopRules.NAME_MAX, a.name.length)
        assertEquals(StopRules.NOTE_MAX, a.note!!.length)
        assertEquals(StopRules.ITEM_MAX, a.items.single().text.length)
        assertEquals("Stop 2", s.stop(StopId("B"))!!.name)
        assertNull(s.stop(StopId("B"))!!.note)
    }

    @Test
    fun userTextNeverAppearsInToString() {
        val item = ChecklistItem(ItemId("i"), "SECRET")
        val stop = Stop(StopId("A"), "SECRET", at(0.0), listOf(Alarm(AlarmId("a"), 300.0)), note = "SECRET", items = listOf(item))
        val noNote = stop.copy(note = null)
        val plan = StopPlan(StopId("A"), "SECRET", at(0.0), emptyList(), note = "SECRET", items = listOf(item))
        val details = StopDetails("SECRET", "SECRET", listOf(item))
        for (text in listOf(item.toString(), stop.toString(), noNote.toString(), plan.toString(), details.toString())) {
            assertFalse(text.contains("SECRET"), text)
        }
        assertTrue(noNote.toString().contains("note=none"))
    }

    @Test
    fun stopIdsLiveOutsideEventAndAlertEquality() {
        val a = TripEvent.AlarmFired(trip, AlarmId("a")).at(StopId("A"))
        assertEquals(TripEvent.AlarmFired(trip, AlarmId("a")), a)
        assertEquals(StopId("A"), a.stopId)
        assertNull(TripEvent.AlarmFired(trip, AlarmId("a")).stopId)
        assertEquals(StopId("A"), TripEvent.AlarmDismissed(trip, AlarmId("a")).at(StopId("A")).stopId)
        assertEquals(StopId("A"), TripEvent.AlarmSnoozed(trip, AlarmId("a"), 5).at(StopId("A")).stopId)
        assertEquals(StopId("A"), TripEvent.ArrivalReached(trip).at(StopId("A")).stopId)
        assertEquals(StopId("A"), TripEvent.LocationLostNearDestination(trip).at(StopId("A")).stopId)
        val ring = AlarmRing.of(Alarm(AlarmId("a"), 300.0), "A")
        val alert = Alert(AlertKind.ARRIVAL, trip, AlarmId("a")).atStop(StopId("A")).withRing(ring)
        assertEquals(StopId("A"), alert.stopId)
        assertEquals(ring, alert.ring)
        assertEquals(Alert(AlertKind.ARRIVAL, trip, AlarmId("a")), alert)
    }
}
