package io.github.vedantjoshi23.kairos.feature.trip.domain

import io.github.vedantjoshi23.kairos.core.kernel.AlarmId
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.core.kernel.TripId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * The plan and stop editors' rules (FEAT-ERRAND-TRIP §3; slice E3): the caps the UI disables
 * at, the order edits, the confirmation each stop action asks for, and the words the trip
 * card and notification use.
 */
class ErrandPlanTest {
    private val base = LatLng(19.0760, 72.8777)

    private fun at(kmNorth: Double) = LatLng(base.lat + kmNorth / 111.195, base.lon)

    private fun stop(name: String, kmNorth: Double, vararg radiiM: Double) =
        StopPlan(StopId(name), name, at(kmNorth), radiiM.mapIndexed { i, r -> AlarmPlan(AlarmId("$name$i"), r) })

    // ---- Caps (FEAT-ERRAND-TRIP §3 and §7) ----

    @Test
    fun capsMatchTheEngine() {
        assertTrue(PlanRules.canAddStop(9))
        assertFalse(PlanRules.canAddStop(StopRules.MAX_STOPS))
        assertTrue(PlanRules.canAddAlarm(2))
        assertFalse(PlanRules.canAddAlarm(3), "DIV-008: a stop has at most three alarms")
        assertFalse(PlanRules.canRemoveAlarm(1), "a stop keeps at least one alarm")
        assertTrue(PlanRules.canRemoveAlarm(2))
        assertTrue(PlanRules.canAddItem(29))
        assertFalse(PlanRules.canAddItem(30))
        assertEquals("Up to 10 stops per trip", PlanRules.STOPS_CAP_TEXT)
        assertEquals("Stop 3", PlanRules.defaultName(3))
    }

    @Test
    fun aPlanAtEveryCapArmsInTheEngine() {
        val stops = (1..StopRules.MAX_STOPS).map { n -> stop("S$n", n.toDouble(), 2_000.0, 1_000.0, 500.0) }
        val s = TripSession.start(TripId("caps"), TravelMode.WALK, stops, 0).first
        assertEquals(30, s.alarms.size)
        assertFalse(PlanRules.canAddStop(s.stops.count { it.isLive }))
    }

    // ---- Order edits (Move up, Move down, drag) ----

    @Test
    fun movedShiftsOneEntryAndIgnoresStaleIndices() {
        val abc = listOf("A", "B", "C")
        assertEquals(listOf("B", "A", "C"), PlanRules.moved(abc, 1, 0))
        assertEquals(listOf("B", "C", "A"), PlanRules.moved(abc, 0, 2))
        assertEquals(listOf("A", "C", "B"), PlanRules.moved(abc, 2, 1))
        assertSame(abc, PlanRules.moved(abc, 0, 0))
        assertSame(abc, PlanRules.moved(abc, -1, 0))
        assertSame(abc, PlanRules.moved(abc, 0, 3))
        assertSame(abc, PlanRules.moved(abc, 5, 1))
    }

    /** Invariant 14: a reorder from the editor changes the visit order only, never what fires. */
    @Test
    fun anEditorReorderChangesOnlyTheVisitOrder() {
        val s = TripSession.start(TripId("order"), TravelMode.WALK, listOf(stop("A", 2.0, 300.0), stop("B", 5.0, 300.0), stop("C", 8.0, 300.0)), 0).first
        val order = PlanRules.moved(s.stops.map { it.id }, 2, 0)
        s.reorderStops(order, 10)
        assertEquals(listOf("C", "A", "B"), s.stops.map { it.name })
        assertEquals("C", s.nextStop.name)
        val fired = s.onFix(Fix(at(2.1), 10.0, 1_000, FixSource.GPS))
            .filterIsInstance<TripEffect.Publish>().map { it.event }.filterIsInstance<TripEvent.AlarmFired>()
        assertEquals(listOf(AlarmId("A0")), fired.map { it.alarmId })
    }

    // ---- Confirmations (FEAT-ERRAND-TRIP §3) ----

    @Test
    fun promptsFollowTheActiveAlarms() {
        val s = TripSession.start(TripId("prompts"), TravelMode.WALK, listOf(stop("A", 2.0, 300.0), stop("B", 5.0, 300.0)), 0).first
        assertEquals(StopPrompt.CONFIRM, s.promptFor(StopId("A")))
        assertEquals(StopPrompt.CONFIRM, s.promptFor(StopId("B")))
        assertEquals(StopPrompt.NONE, s.promptFor(StopId("nope")))

        // A's alarm rings and is dismissed: A needs no confirmation, and B is now the last armed stop.
        val alarmA = s.stop(StopId("A"))!!.alarms.single().id
        s.onFix(Fix(at(2.0), 10.0, 1_000, FixSource.GPS))
        s.dismiss(alarmA, 2_000)
        assertEquals(StopPrompt.NONE, s.promptFor(StopId("A")))
        assertEquals(StopPrompt.END_TRIP, s.promptFor(StopId("B")))

        // Removing it is the same as "End trip" (R2).
        val effects = s.removeStop(StopId("B"), 3_000)
        assertTrue(effects.filterIsInstance<TripEffect.Publish>().any { it.event is TripEvent.TripEnded })
        assertTrue(s.ended)
    }

    @Test
    fun aRemovedStopAsksNothing() {
        val s = TripSession.start(TripId("removed"), TravelMode.WALK, listOf(stop("A", 2.0, 300.0), stop("B", 5.0, 300.0), stop("C", 8.0, 300.0)), 0).first
        s.removeStop(StopId("A"), 1_000)
        assertEquals(StopPrompt.NONE, s.promptFor(StopId("A")))
        assertEquals(StopPrompt.CONFIRM, s.promptFor(StopId("B")))
    }

    // ---- Words ----

    @Test
    fun theNotificationReadsErrandStopsAndNext() {
        assertEquals("Errand · 3 stops · next: Grocer A, 1.2 km", ErrandText.notification(3, "Grocer A", 1_234.0))
        assertEquals("Errand · 2 stops · next: Pharmacy", ErrandText.notification(2, "Pharmacy", null))
        assertEquals("Errand · 1 stop", ErrandText.summary(1))
    }

    @Test
    fun stateTicksAndItemLabels() {
        assertEquals(listOf("Not yet", "Arrived", "Done", "Removed"), StopState.entries.map { ErrandText.state(it) })
        assertEquals("No items", ErrandText.ticked(0, 0))
        assertEquals("0 of 1 item", ErrandText.ticked(0, 1))
        assertEquals("1 of 2 items", ErrandText.ticked(1, 2))
        assertEquals("x, not got", ErrandText.item("x", false))
        assertEquals("x, got", ErrandText.item("x", true))
        assertEquals("Remove Grocer A?", ErrandText.removeTitle("Grocer A"))
        assertEquals("Its alarms will be turned off.", ErrandText.REMOVE_TEXT)
        assertEquals("Done at Grocer A?", ErrandText.doneTitle("Grocer A"))
        assertEquals("Its alarms will be turned off.", ErrandText.doneText(endsTrip = false))
        assertEquals("Its alarms will be turned off, and this ends the trip.", ErrandText.doneText(endsTrip = true))
    }
}
