package io.github.vedantjoshi23.kairos.feature.trip.domain

import io.github.vedantjoshi23.kairos.core.kernel.AlarmId
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.core.kernel.TripId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The errand alarm screen's model (FEAT-ERRAND-TRIP §3; slice E4): one card per ringing alarm,
 * newest first, none merged (Invariant 15); the card text, the TalkBack announcement, the
 * lock-screen rule, the R25 labels and the end-of-trip summary.
 */
class AlarmScreenTest {
    private val base = LatLng(19.0760, 72.8777)
    private val trip = TripId("e4")

    private fun at(kmNorth: Double) = LatLng(base.lat + kmNorth / 111.195, base.lon)
    private fun fix(kmNorth: Double, t: Long) = Fix(at(kmNorth), 10.0, t, FixSource.GPS)

    private fun stop(name: String, kmNorth: Double, vararg radiiM: Double, items: List<String> = emptyList(), note: String? = null) = StopPlan(
        id = StopId(name),
        name = name,
        position = at(kmNorth),
        alarms = radiiM.mapIndexed { i, r -> AlarmPlan(AlarmId("$name$i"), r) },
        note = note,
        items = items.mapIndexed { i, text -> ChecklistItem(ItemId("$name-$i"), text) },
    )

    private fun start(vararg stops: StopPlan) = TripSession.start(trip, TravelMode.WALK, stops.toList(), 0).first

    @Test
    fun twoCloseStopsRingAsTwoCardsNewestFirst() {
        // Two stops 150 m apart with 300 m alarms (FEAT-ERRAND-TRIP §7).
        val s = start(stop("A", 0.0, 300.0, items = listOf("x", "y")), stop("B", 0.15, 300.0, items = listOf("z")))
        assertTrue(s.ringing().isEmpty())
        s.onFix(fix(-0.2, 1_000)) // 200 m from A, 350 m from B: A only
        assertEquals(listOf("A0"), s.ringing().map { it.alarmId.value })
        s.onFix(fix(0.0, 2_000)) // B joins
        val cards = s.ringing()
        assertEquals(listOf("B0", "A0"), cards.map { it.alarmId.value })
        assertEquals(listOf("z"), cards[0].items.map { it.text })
        assertEquals(listOf("x", "y"), cards[1].items.map { it.text })
        assertEquals("300 m alarm · B", cards[0].title)
    }

    @Test
    fun snoozedAlarmsLeaveTheListAndReRingAsTheNewest() {
        val s = start(stop("A", 0.0, 300.0), stop("B", 0.15, 300.0))
        s.onFix(fix(0.0, 1_000))
        assertEquals(2, s.ringing().size)
        val newest = s.ringing().first().alarmId
        val older = s.ringing().last().alarmId
        s.snooze(older, 2_000)
        assertEquals(listOf(newest), s.ringing().map { it.alarmId })
        s.onTick(2_000 + TripSession.SNOOZE_MS)
        assertEquals(listOf(older, newest), s.ringing().map { it.alarmId })
        s.dismiss(older, 200_000)
        s.dismiss(newest, 200_001)
        assertTrue(s.ended)
        assertTrue(s.ringing().isEmpty())
    }

    @Test
    fun ticksShowOnTheCardAndOtherArmedAlarmsAreListed() {
        val s = start(stop("A", 0.0, 300.0, 2_000.0, 800.0, items = listOf("x", "y")))
        s.onFix(fix(0.5, 1_000)) // inside 2 km and 800 m, outside 300 m
        val cards = s.ringing()
        assertEquals(2, cards.size)
        val card = cards.first { it.radiusM == 800.0 }
        assertEquals(listOf(300.0), card.otherArmedRadiiM)
        assertEquals("Within 800 m of A\n1 more alarm armed (300 m)", AlarmScreenText.detail(card, null))
        s.setItemChecked(StopId("A"), ItemId("A-0"), true, 2_000)
        val ticked = s.ringing().first { it.radiusM == 800.0 }
        assertEquals(listOf(true, false), ticked.items.map { it.checked })
        assertFalse(AlarmScreenText.allTicked(ticked))
        s.setItemChecked(StopId("A"), ItemId("A-1"), true, 3_000)
        assertTrue(AlarmScreenText.allTicked(s.ringing().first()))
    }

    @Test
    fun detailLinesMatchTheOneStopScreen() {
        val card = RingingCard(AlarmId("a"), StopId("s"), "Dropped pin", "10 km alarm", null, 10_000.0, null, emptyList(), listOf(2_000.0, 5_000.0))
        assertEquals(
            "Within 10 km of Dropped pin\nNow 9.6 km away\n2 more alarms armed (5 km, 2 km)",
            AlarmScreenText.detail(card, 9_600.0),
        )
        assertEquals("Within 10 km of Dropped pin", AlarmScreenText.detail(card.copy(otherArmedRadiiM = emptyList()), null))
        assertEquals("10 km alarm · Dropped pin", card.title)
        assertFalse(card.toString().contains("Dropped pin"))
    }

    @Test
    fun announcementAndLockScreenWords() {
        val items = listOf(ChecklistItem(ItemId("1"), "x"), ChecklistItem(ItemId("2"), "y"), ChecklistItem(ItemId("3"), "w", checked = true))
        val card = RingingCard(AlarmId("a"), StopId("s"), "Grocer A", "300 m alarm", "Back door", 300.0, null, items)
        assertEquals("Arriving at Grocer A. 2 items: x, y", AlarmScreenText.announcement(card, showItems = true))
        assertEquals("Arriving at Grocer A.", AlarmScreenText.announcement(card, showItems = false))
        assertEquals("Arriving at Grocer A. 1 item: x", AlarmScreenText.announcement(card.copy(items = items.take(1)), showItems = true))
        assertEquals("Arriving at Grocer A.", AlarmScreenText.announcement(card.copy(items = emptyList()), showItems = true))
        assertEquals("Unlock to see 3 items", AlarmScreenText.unlockHint(card))
        assertEquals("Unlock to see 1 item", AlarmScreenText.unlockHint(card.copy(items = items.take(1))))
        assertEquals("Unlock to see the note", AlarmScreenText.unlockHint(card.copy(items = emptyList(), note = "n")))
        assertNull(AlarmScreenText.unlockHint(card.copy(items = emptyList())))
        assertEquals("Within 300 m of Grocer A", AlarmScreenText.within(300.0, "Grocer A"))
        assertEquals("2 alarms ringing", AlarmScreenText.ringing(2))
        assertEquals("1 alarm ringing", AlarmScreenText.ringing(1))
        assertFalse(AlarmScreenText.allTicked(card.copy(items = emptyList())))
    }

    @Test
    fun stopDetailsHideOnlyOverTheLockScreenWithTheSettingOff() {
        assertTrue(AlarmScreenText.showDetails(showOnLockScreen = true, locked = true))
        assertTrue(AlarmScreenText.showDetails(showOnLockScreen = true, locked = false))
        assertTrue(AlarmScreenText.showDetails(showOnLockScreen = false, locked = false))
        assertFalse(AlarmScreenText.showDetails(showOnLockScreen = false, locked = true))
    }

    @Test
    fun interruptedTextNamesTheArmedStopsFromTheBootRecord() {
        assertEquals("2 stops still armed: Grocer A, Pharmacy", AlarmScreenText.interrupted(listOf("Grocer A", "Pharmacy"), 2))
        assertEquals(
            "7 stops still armed: A, B, C, D, E and 2 more",
            AlarmScreenText.interrupted(listOf("A", "B", "C", "D", "E"), 7),
        )
        assertNull(AlarmScreenText.interrupted(emptyList(), 0))
        assertNull(AlarmScreenText.interrupted(listOf("A"), 1))
    }

    @Test
    fun theSummaryListsUntickedItemsPerStopAndNeverKeepsTheTripAlive() {
        val s = start(stop("A", 0.0, 300.0, items = listOf("x", "y")), stop("B", 5.0, 300.0, items = listOf("z")), stop("C", 9.0, 300.0))
        s.setItemChecked(StopId("A"), ItemId("A-0"), true, 1_000)
        s.removeStop(StopId("C"), 1_500)
        s.onFix(fix(0.0, 2_000))
        s.dismiss(AlarmId("A0"), 3_000)
        assertFalse(s.ended)
        s.markStopDone(StopId("B"), 4_000)
        // Every alarm is dismissed: the trip ends (R2) though items are unticked (Law 3).
        assertTrue(s.ended)
        val summary = s.summary()!!
        assertEquals(listOf("A", "B"), summary.stops.map { it.name })
        assertEquals(listOf(listOf("y"), listOf("z")), summary.stops.map { it.unticked })
        assertEquals(listOf(StopState.ARRIVED, StopState.DONE), summary.stops.map { it.state })
        assertEquals("2 items not ticked", TripSummary.lead(summary))
        assertEquals("Still to get: y", TripSummary.line(summary.stops[0]))
        assertEquals("TripSummary(stops=2, unticked=2)", summary.toString())
        assertEquals("SummaryStop(state=ARRIVED, unticked=1)", summary.stops[0].toString())
    }

    @Test
    fun summaryWordsAndOneStopTrips() {
        val done = SummaryStop("A", StopState.DONE, emptyList())
        assertEquals("Nothing left to get", TripSummary.line(done))
        assertEquals("Everything was ticked", TripSummary.lead(TripSummary("t", listOf(done))))
        assertEquals("1 item not ticked", TripSummary.lead(TripSummary("t", listOf(done.copy(unticked = listOf("x"))))))
        // A one-stop trip without items ends as FEAT-ARRIVAL-ALARM does: no summary.
        val one = TripSession.start(trip, Destination(at(0.0), "Pin"), TravelMode.RAIL, listOf(AlarmId("a") to 500.0), 0).first
        assertNull(one.summary())
        // With items, even one stop gets its summary.
        val listed = start(stop("A", 0.0, 300.0, items = listOf("x")))
        assertEquals(listOf("x"), listed.summary()!!.stops.single().unticked)
    }
}
