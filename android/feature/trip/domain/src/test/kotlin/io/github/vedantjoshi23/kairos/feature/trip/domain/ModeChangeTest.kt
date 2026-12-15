package io.github.vedantjoshi23.kairos.feature.trip.domain

import io.github.vedantjoshi23.kairos.core.kernel.AlarmId
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.core.kernel.TripId
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The mid-trip mode change (FEAT-COMMUTE-MODE §3 and §7; DOM-TRIP v1.3.0 Invariant 18; R29;
 * K1). A change only ever makes safety behaviour earlier: each armed stop keeps the larger of
 * its old and new arrival defaults, R3 uses the highest speed cap of any mode used, and radius
 * alarms are untouched. Stops lie on a north-south line through [base].
 */
class ModeChangeTest {
    private val base = LatLng(19.0760, 72.8777)
    private val trip = TripId("mode-change")

    private fun at(kmNorth: Double) = LatLng(base.lat + kmNorth / 111.195, base.lon)
    private fun fix(kmNorth: Double, t: Long) = Fix(at(kmNorth), 10.0, t, FixSource.GPS)

    private fun stop(name: String, kmNorth: Double, vararg radiiM: Double) =
        StopPlan(StopId(name), name, at(kmNorth), radiiM.mapIndexed { i, r -> AlarmPlan(AlarmId("$name$i"), r) })

    private fun start(mode: TravelMode, vararg stops: StopPlan) = TripSession.start(trip, mode, stops.toList(), 0).first

    private fun List<TripEffect>.events() = filterIsInstance<TripEffect.Publish>().map { it.event }
    private fun List<TripEffect>.raised() = filterIsInstance<TripEffect.Raise>().map { it.alert }
    private fun List<TripEffect>.arrivals() = events().filterIsInstance<TripEvent.ArrivalReached>().map { it.stopId }
    private fun List<TripEffect>.lost() = raised().any { it.kind == AlertKind.LOCATION_LOST }

    // ---- The two named tests of FEAT-COMMUTE-MODE §3 ----

    @Test
    fun railToWalk_neverDelaysAnR4ArrivalOrAnR3Alert() {
        val changed = start(TravelMode.RAIL, stop("A", 10.0, 5_000.0))
        val control = start(TravelMode.RAIL, stop("A", 10.0, 5_000.0))
        assertTrue(changed.changeTripMode(TravelMode.WALK).isEmpty())
        assertEquals(TravelMode.WALK, changed.mode)
        // R17: A keeps rail's 500 m, not walking's 100 m.
        assertEquals(500.0, changed.arrivalDistanceM(StopId("A")))
        // R3: still rail's 50 m/s, not walking's 2.5 m/s.
        assertEquals(TravelMode.RAIL.maxSpeedMps, changed.r3SpeedCapMps)

        // GPS drops 10 km out: by rail, 120 s covers 6 km, inside A's 5 km radius.
        for (s in listOf(changed, control)) s.onFix(fix(0.0, 1_000))
        val lostChanged = changed.onTick(121_000)
        assertEquals(control.onTick(121_000), lostChanged)
        assertTrue(lostChanged.lost())

        // The arrival at 400 m is reported on the same fix as on rail.
        for (s in listOf(changed, control)) s.onFix(fix(10.0 - 2.5, 130_000))
        val arrival = changed.onFix(fix(10.0 - 0.4, 140_000))
        assertEquals(control.onFix(fix(10.0 - 0.4, 140_000)), arrival)
        assertEquals(listOf(StopId("A")), arrival.arrivals())
    }

    @Test
    fun walkToRail_makesTheR4ArrivalAndTheR3AlertEarlier() {
        val changed = start(TravelMode.WALK, stop("A", 10.0, 5_000.0))
        val control = start(TravelMode.WALK, stop("A", 10.0, 5_000.0))
        changed.changeTripMode(TravelMode.RAIL)
        assertEquals(500.0, changed.arrivalDistanceM(StopId("A")))
        assertEquals(100.0, control.arrivalDistanceM(StopId("A")))
        assertEquals(TravelMode.RAIL.maxSpeedMps, changed.r3SpeedCapMps)

        // R3: GPS drops 10 km out. Walking 120 s covers 300 m; only the rail cap (6 km) reaches A's 5 km radius.
        for (s in listOf(changed, control)) s.onFix(fix(0.0, 1_000))
        assertTrue(changed.onTick(121_000).lost())
        assertFalse(control.onTick(121_000).lost())

        // The radius alarm fires on the same fix in both trips.
        for (s in listOf(changed, control)) s.onFix(fix(10.0 - 2.5, 125_000))
        // R17: at 400 m only the changed trip has arrived.
        val a = changed.onFix(fix(10.0 - 0.4, 130_000))
        val b = control.onFix(fix(10.0 - 0.4, 130_000))
        assertEquals(listOf(StopId("A")), a.arrivals())
        assertTrue(b.arrivals().isEmpty())
        assertEquals(AlarmState.FIRED, changed.stop(StopId("A"))!!.alarms.single().state)
        assertEquals(AlarmState.FIRED, control.stop(StopId("A"))!!.alarms.single().state)
        // Walking reaches it later, at 100 m.
        assertEquals(listOf(StopId("A")), control.onFix(fix(10.0 - 0.09, 140_000)).arrivals())
    }

    // ---- Invariant 18, over every pair of modes ----

    /**
     * Seeded scripts of fixes, ticks, snoozes and dismissals over 1–4 stops. A trip whose mode
     * changes at a random step is compared with the same trip unchanged: every radius alarm
     * fires on the same step, every arrival comes no later, and every R3 alert of the unchanged
     * trip was already raised by the changed one in the same loss episode.
     */
    @Test
    fun aChangeNeverDelaysAnyAlarmArrivalOrLocationLossAlert() {
        for (seed in 0 until 400) {
            val rnd = Random(seed)
            val from = TravelMode.entries[rnd.nextInt(4)]
            val to = TravelMode.entries[rnd.nextInt(4)]
            val plan = (0 until 1 + rnd.nextInt(4)).map { i ->
                stop("S$i", 2.0 + rnd.nextDouble() * 20.0, *DoubleArray(1 + rnd.nextInt(3)) { 200.0 + rnd.nextInt(8_000) })
            }
            val changed = TripSession.start(trip, from, plan, 0).first
            val control = TripSession.start(trip, from, plan, 0).first
            val changeAt = rnd.nextInt(40)
            val firstArrival = HashMap<StopId, Int>()
            var lostThisEpisode = false
            var t = 0L
            repeat(60) { n ->
                val step = "seed $seed ($from -> $to at $changeAt) step $n"
                if (n == changeAt) assertTrue(changed.changeTripMode(to).isEmpty(), step)
                t += 1_000L * (1 + rnd.nextInt(200))
                val (c, u) = when (rnd.nextInt(10)) {
                    in 0..4 -> {
                        lostThisEpisode = false
                        val f = fix(rnd.nextDouble() * 24.0, t)
                        changed.onFix(f) to control.onFix(f)
                    }
                    in 5..7 -> changed.onTick(t) to control.onTick(t)
                    8 -> {
                        val id = control.alarms.filter { it.state == AlarmState.FIRED }.randomOrNull(rnd)?.id
                        if (id == null) emptyList<TripEffect>() to emptyList() else changed.snooze(id, t) to control.snooze(id, t)
                    }
                    else -> {
                        val id = control.alarms.filter { it.state.isActive }.randomOrNull(rnd)?.id
                        if (id == null) emptyList<TripEffect>() to emptyList() else changed.dismiss(id, t) to control.dismiss(id, t)
                    }
                }
                // Radius alarms are unaffected (Invariant 18).
                assertEquals(u.events().filterIsInstance<TripEvent.AlarmFired>(), c.events().filterIsInstance<TripEvent.AlarmFired>(), step)
                assertEquals(u.raised().filter { it.kind == AlertKind.ARRIVAL }, c.raised().filter { it.kind == AlertKind.ARRIVAL }, step)
                assertEquals(control.alarms, changed.alarms, step)
                // Arrivals only ever come sooner.
                c.arrivals().forEach { id -> firstArrival.putIfAbsent(id!!, n) }
                u.arrivals().forEach { id -> assertTrue((firstArrival[id!!] ?: Int.MAX_VALUE) <= n, "$step: arrival at $id delayed") }
                // R3 only ever comes sooner.
                if (c.lost()) lostThisEpisode = true
                if (u.lost()) assertTrue(lostThisEpisode, "$step: location-loss alert delayed")
                assertEquals(control.ended, changed.ended, step)
                for (s in control.stops) assertTrue(changed.arrivalDistanceM(s.id) >= control.arrivalDistanceM(s.id), step)
            }
        }
    }

    /** A change back to the first mode cannot undo the earlier change's raises (the larger value is kept). */
    @Test
    fun aChangeBackKeepsTheHigherDefaultsAndCap() {
        val s = start(TravelMode.WALK, stop("A", 5.0, 1_000.0))
        s.changeTripMode(TravelMode.ROAD)
        s.changeTripMode(TravelMode.CYCLE)
        s.changeTripMode(TravelMode.WALK)
        assertEquals(TravelMode.WALK, s.mode)
        assertEquals(500.0, s.arrivalDistanceM(StopId("A")))
        assertEquals(TravelMode.ROAD.maxSpeedMps, s.r3SpeedCapMps)
    }

    // ---- K1 (FEAT-COMMUTE-MODE §3 and §7) ----

    @Test
    fun k1_aRaisedArrivalDistanceMakesAnArmAnywayAlarmFireOnTheNextFix() {
        // 'Arm anyway' (R4): the user is 150 m from A when arming, inside its 200 m radius.
        val s = start(TravelMode.WALK, stop("A", 0.15, 200.0), stop("B", 9.0, 2_000.0))
        assertEquals(100.0, s.arrivalDistanceM(StopId("A")))
        s.changeTripMode(TravelMode.RAIL)
        assertEquals(200.0, s.arrivalDistanceM(StopId("A")), "raised above the user's 150 m")
        val next = s.onFix(fix(0.0, 1_000))
        assertEquals(listOf(AlarmId("A0")), next.events().filterIsInstance<TripEvent.AlarmFired>().map { it.alarmId })
        assertEquals(listOf(StopId("A")), next.arrivals())
        assertEquals(StopId("A"), next.raised().single { it.kind == AlertKind.ARRIVAL }.stopId)
        // B's radius alarm is evaluated as before: 9 km away, it stays armed.
        assertEquals(AlarmState.ARMED, s.stop(StopId("B"))!!.alarms.single().state)
    }

    @Test
    fun k1_midTripPreflightIsAdvisoryAndNeverDisarmsPausesOrEndsTheTrip() {
        val nothing = PreflightInput(
            disclosureRecorded = false, locationPermissionGranted = false, systemLocationOn = false,
            fixSourceAvailable = false, preciseGranted = false, reportedAccuracyM = null,
            notificationsGranted = false, alarmVolume = 0, alarmVolumeMax = 16, fullScreenIntentAvailable = false,
            smallestRadiusM = 200.0, unplayableToneAlarms = listOf("Grocer A"),
        )
        val atArming = Preflight.check(nothing)
        assertFalse(Preflight.canStart(atArming), "these findings would block arming")
        val midTrip = Preflight.midTrip(atArming)
        assertEquals(atArming.map { it.item }, midTrip.map { it.item })
        assertEquals(atArming.map { it.alarmNames }, midTrip.map { it.alarmNames })
        assertTrue(midTrip.all { it.severity == Severity.WARN })
        assertTrue(Preflight.canStart(midTrip))

        // The change applies regardless: nothing is cleared, disarmed or ended.
        val s = start(TravelMode.RAIL, stop("A", 5.0, 1_000.0), stop("B", 8.0, 300.0))
        s.onFix(fix(4.5, 1_000)) // A rings
        val ringing = s.alarms.map { it.state }
        assertTrue(s.changeTripMode(TravelMode.WALK).isEmpty())
        assertEquals(ringing, s.alarms.map { it.state })
        assertFalse(s.ended)
        assertTrue(s.hasActiveAlarm)
        // The R24 timer is not touched, so the stale prompt is never pushed back.
        assertEquals(1_000L, s.lastProgressElapsedMs)
    }

    // ---- Edges ----

    @Test
    fun theSameModeAndAnEndedTripAreNoOps() {
        val s = start(TravelMode.ROAD, stop("A", 5.0, 1_000.0))
        assertTrue(s.changeTripMode(TravelMode.ROAD).isEmpty())
        assertEquals(TravelMode.ROAD.maxSpeedMps, s.r3SpeedCapMps)
        s.end()
        assertTrue(s.changeTripMode(TravelMode.RAIL).isEmpty())
        assertEquals(TravelMode.ROAD, s.mode)
        assertEquals(TravelMode.ROAD.maxSpeedMps, s.r3SpeedCapMps)
    }

    @Test
    fun onlyArmedStopsAreRaisedAndAStopAddedLaterUsesTheNewMode() {
        val s = start(TravelMode.WALK, stop("A", 0.0, 300.0), stop("B", 5.0, 300.0))
        s.onFix(fix(0.0, 1_000))
        s.dismiss(AlarmId("A0"), 2_000) // A is done: nothing armed there
        s.changeTripMode(TravelMode.RAIL)
        assertEquals(TravelMode.WALK.arrivalDefaultM, s.stop(StopId("A"))!!.arrivalDefaultM)
        assertEquals(TravelMode.RAIL.arrivalDefaultM, s.stop(StopId("B"))!!.arrivalDefaultM)
        s.changeTripMode(TravelMode.WALK)
        s.addStop(stop("C", 9.0, 2_000.0), 3_000)
        assertEquals(TravelMode.WALK.arrivalDefaultM, s.stop(StopId("C"))!!.arrivalDefaultM)
        assertEquals(TravelMode.RAIL.arrivalDefaultM, s.stop(StopId("B"))!!.arrivalDefaultM)
    }

    @Test
    fun restoreKeepsTheStoredDefaultsAndCapButNeverBelowTheMode() {
        val stops = listOf(
            Stop(StopId("A"), "A", at(5.0), listOf(Alarm(AlarmId("A0"), 1_000.0)), arrivalDefaultM = 500.0),
            Stop(StopId("B"), "B", at(9.0), listOf(Alarm(AlarmId("B0"), 1_000.0))),
        )
        val (s, _) = TripSession.restore(trip, TravelMode.WALK, stops, 0, r3SpeedCapMps = TravelMode.RAIL.maxSpeedMps)
        assertEquals(TravelMode.WALK, s.mode)
        assertEquals(TravelMode.RAIL.maxSpeedMps, s.r3SpeedCapMps)
        assertEquals(500.0, s.arrivalDistanceM(StopId("A")))
        assertEquals(100.0, s.arrivalDistanceM(StopId("B")), "a stop stored without one gets the mode's")
        // A stored cap lower than the mode's (never written by Kairos) is lifted to the mode's.
        assertEquals(TravelMode.ROAD.maxSpeedMps, TripSession.restore(trip, TravelMode.ROAD, stops, 0, r3SpeedCapMps = 1.0).first.r3SpeedCapMps)
        assertEquals(TravelMode.ROAD.maxSpeedMps, TripSession.restore(trip, TravelMode.ROAD, stops, 0).first.r3SpeedCapMps)
    }

    @Test
    fun aOneStopTripStartsWithTheModeDefaults() {
        val (s, _) = TripSession.start(trip, Destination(at(5.0), "Home"), TravelMode.CYCLE, listOf(AlarmId("w") to 1_000.0), 0)
        assertEquals(TravelMode.CYCLE.arrivalDefaultM, s.stops.single().arrivalDefaultM)
        assertEquals(TravelMode.CYCLE.maxSpeedMps, s.r3SpeedCapMps)
        assertEquals(TravelMode.CYCLE.arrivalDefaultM, ArrivalPolicy.arrivalDistanceM(TravelMode.CYCLE.arrivalDefaultM, emptyList()))
    }
}
