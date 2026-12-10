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
 * The owner-proxy ruling on DIV-009's stale-fix edge: "Arm anyway" arms PENDING_ARRIVAL. A
 * confirming fix (at most 30 s old on elapsed realtime, accuracy within max(100 m, 10% of the
 * radius), and distance + accuracy within the radius) makes it ARRIVAL; any fix outside the
 * radius makes it RADIUS at once, with no margin; 120 s with neither, or a restart, makes it
 * RADIUS. It never fires while pending, and R3 treats it as a radius alarm.
 *
 * Invariant (the ruling, point 8): apart from an alarm confirmed inside its radius by a
 * qualifying fix, an R4 alarm never fires later than a RADIUS alarm with the same radius
 * would. While pending it may hold back for at most the 120 s timeout, and from the moment it
 * is RADIUS it fires on every fix a RADIUS alarm fires on ([theInvariantHoldsOverRandomScripts]).
 *
 * The clock is a fake elapsed realtime ([now]). The stop lies 20 km north of [base]; [away]
 * places a fix the given distance south of it.
 */
class ArmAnywayPendingTest {
    private val base = LatLng(19.0760, 72.8777)
    private val trip = TripId("arm-anyway-pending")
    private val a = AlarmId("a")
    private val stopKm = 20.0

    private var now = 0L
    private val clock = ElapsedClock { now }

    private fun at(kmNorth: Double) = LatLng(base.lat + kmNorth / 111.195, base.lon)

    /** A fix [m] metres from the stop, taken at [takenAt] (default: now), with [accuracyM]. */
    private fun away(m: Double, takenAt: Long = now, accuracyM: Double = 10.0) =
        Fix(at(stopKm - m / 1000.0), accuracyM, takenAt, FixSource.GPS)

    private fun armAnyway(radiusM: Double, mode: TravelMode = TravelMode.RAIL, withClock: Boolean = true) =
        TripSession.start(
            trip,
            Destination(at(stopKm), "Station"),
            mode,
            listOf(a to radiusM),
            now,
            triggerModes = mapOf(a to AlarmTriggerMode.PENDING_ARRIVAL),
            clock = if (withClock) clock else null,
        ).first

    private fun TripSession.mode() = alarms.single().triggerMode
    private fun TripSession.state() = alarms.single().state
    private fun List<TripEffect>.fired() = filterIsInstance<TripEffect.Publish>().map { it.event }.filterIsInstance<TripEvent.AlarmFired>().map { it.alarmId }
    private fun List<TripEffect>.lost() = filterIsInstance<TripEffect.Raise>().any { it.alert.kind == AlertKind.LOCATION_LOST }

    // ---- (a) a stale arming fix while actually just outside ----

    @Test
    fun a_staleArmingFixWhileActually50mOutside_theFirstFreshFixRevertsAndItFiresAtTheRadius() {
        val s = armAnyway(10_000.0)
        assertEquals(AlarmTriggerMode.PENDING_ARRIVAL, s.mode())
        // The stale fix the arm form saw (9.9 km, 40 s old) is delivered: it neither confirms nor fires.
        now = 40_000
        assertTrue(s.onFix(away(9_900.0, takenAt = 0)).fired().isEmpty())
        assertEquals(AlarmTriggerMode.PENDING_ARRIVAL, s.mode())
        // The first fresh fix: really 50 m outside. RADIUS at once, with no margin.
        now = 45_000
        assertTrue(s.onFix(away(10_050.0)).fired().isEmpty())
        assertEquals(AlarmTriggerMode.RADIUS, s.mode())
        now = 50_000
        assertEquals(listOf(a), s.onFix(away(9_990.0)).fired(), "fires on entering the radius")
    }

    // ---- (b) a fresh, accurate fix inside confirms ARRIVAL ----

    @Test
    fun b_aFreshAccurateInsideFixConfirms_andItFiresOnlyAtTheArrivalDistance() {
        val s = armAnyway(10_000.0)
        now = 2_000
        assertTrue(s.onFix(away(5_000.0, takenAt = 1_000)).fired().isEmpty())
        assertEquals(AlarmTriggerMode.ARRIVAL, s.mode())
        now = 200_000 // long past the timeout: a confirmed alarm stays ARRIVAL
        assertTrue(s.onTick(now).fired().isEmpty())
        assertEquals(AlarmTriggerMode.ARRIVAL, s.mode())
        assertTrue(s.onFix(away(1_000.0)).fired().isEmpty())
        assertTrue(s.onFix(away(510.0)).fired().isEmpty())
        assertEquals(listOf(a), s.onFix(away(490.0)).fired(), "rail's 500 m arrival distance")
    }

    @Test
    fun b_aConfirmingFixAlreadyWithinTheArrivalDistanceFiresOnThatFix() {
        val s = armAnyway(2_000.0)
        assertEquals(listOf(a), s.onFix(away(300.0)).fired())
        assertEquals(AlarmTriggerMode.ARRIVAL, s.mode())
    }

    // ---- (c) inaccurate fixes: pending until the timeout, then RADIUS ----

    @Test
    fun c_insideButInaccurate_staysPendingThenTheTimeoutMakesItRadiusAndItFiresOnTheNextFix() {
        val s = armAnyway(10_000.0) // accuracy bound: max(100 m, 1 km) = 1 km
        for (t in listOf(10_000L, 40_000L, 70_000L, 100_000L)) {
            now = t
            assertTrue(s.onFix(away(5_000.0, accuracyM = 1_500.0)).fired().isEmpty(), "t=$t")
            assertTrue(s.onTick(now).fired().isEmpty())
            assertEquals(AlarmTriggerMode.PENDING_ARRIVAL, s.mode(), "t=$t")
        }
        now = 119_999
        s.onTick(now)
        assertEquals(AlarmTriggerMode.PENDING_ARRIVAL, s.mode())
        now = 120_000
        assertTrue(s.onTick(now).fired().isEmpty(), "the timeout itself does not ring")
        assertEquals(AlarmTriggerMode.RADIUS, s.mode())
        now = 125_000
        assertEquals(listOf(a), s.onFix(away(5_000.0, accuracyM = 1_500.0)).fired())
    }

    @Test
    fun c_theTimeoutAlsoAppliesOnAFixWithNoTickBetween() {
        val s = armAnyway(10_000.0)
        now = 130_000
        // This fix would confirm, but the 120 s are up: RADIUS, and it is inside, so it rings.
        assertEquals(listOf(a), s.onFix(away(5_000.0)).fired())
        assertEquals(AlarmTriggerMode.RADIUS, s.mode())
    }

    // ---- (d) the accuracy circle must lie inside the radius ----

    @Test
    fun d_distancePlusAccuracyBeyondTheRadius_staysPending() {
        val s = armAnyway(2_000.0) // accuracy bound: max(100 m, 200 m) = 200 m
        now = 1_000
        assertTrue(s.onFix(away(1_950.0, accuracyM = 100.0)).fired().isEmpty())
        assertEquals(AlarmTriggerMode.PENDING_ARRIVAL, s.mode())
        now = 2_000
        assertTrue(s.onFix(away(1_840.0, accuracyM = 150.0)).fired().isEmpty(), "1 840 + 150 <= 2 000: confirms")
        assertEquals(AlarmTriggerMode.ARRIVAL, s.mode())
    }

    // ---- (e) outside, then back inside ----

    @Test
    fun e_pendingThenAnOutsideFixThenBackInside_firesAtTheRadius() {
        val s = armAnyway(2_000.0)
        now = 5_000
        assertTrue(s.onFix(away(2_010.0)).fired().isEmpty(), "10 m out: no margin while pending")
        assertEquals(AlarmTriggerMode.RADIUS, s.mode())
        now = 10_000
        assertEquals(listOf(a), s.onFix(away(1_990.0)).fired())
    }

    // ---- (f) restart while pending ----

    @Test
    fun f_aRestartWhilePendingResumesAsRadius_aConfirmedAlarmStaysArrival() {
        val s = armAnyway(10_000.0)
        now = 1_000
        s.onFix(away(5_000.0, accuracyM = 2_000.0)) // not confirming
        assertEquals(AlarmTriggerMode.PENDING_ARRIVAL, s.mode())
        assertEquals(listOf("PENDING_ARRIVAL"), s.bootRecord(null).alarmTriggerModes)

        now = 900_000
        val (resumed, effects) = TripSession.restore(trip, TravelMode.RAIL, s.stops, now, clock = clock)
        assertTrue(effects.none { it is TripEffect.Raise })
        assertEquals(AlarmTriggerMode.RADIUS, resumed.mode())
        assertEquals(listOf(a), resumed.onFix(away(5_000.0)).fired())

        val confirmed = armAnyway(10_000.0)
        confirmed.onFix(away(5_000.0))
        assertEquals(AlarmTriggerMode.ARRIVAL, confirmed.mode())
        val (kept, _) = TripSession.restore(trip, TravelMode.RAIL, confirmed.stops, now, clock = clock)
        assertEquals(AlarmTriggerMode.ARRIVAL, kept.mode())
        assertTrue(kept.onFix(away(4_000.0)).fired().isEmpty())
    }

    // ---- (g) K1 with a confirmed alarm ----

    @Test
    fun g_k1_walkToRailAfterConfirmation_firesOnTheNextFix() {
        val s = armAnyway(2_000.0, TravelMode.WALK)
        now = 1_000
        assertTrue(s.onFix(away(300.0)).fired().isEmpty())
        assertEquals(AlarmTriggerMode.ARRIVAL, s.mode())
        s.changeTripMode(TravelMode.RAIL)
        now = 2_000
        assertEquals(listOf(a), s.onFix(away(300.0)).fired())
    }

    // ---- (i) the injected clock bounds ----

    @Test
    fun i_aConfirmingFixIsAtMost30sOldOnTheInjectedClock() {
        val fresh = armAnyway(10_000.0)
        now = 30_000
        fresh.onFix(away(5_000.0, takenAt = 0))
        assertEquals(AlarmTriggerMode.ARRIVAL, fresh.mode(), "exactly 30 s old confirms")

        now = 0
        val stale = armAnyway(10_000.0)
        now = 30_001
        stale.onFix(away(5_000.0, takenAt = 0))
        assertEquals(AlarmTriggerMode.PENDING_ARRIVAL, stale.mode())

        now = 0
        val future = armAnyway(10_000.0)
        future.onFix(away(5_000.0, takenAt = 5_000))
        assertEquals(AlarmTriggerMode.PENDING_ARRIVAL, future.mode(), "a fix from the future is not trusted")
    }

    @Test
    fun i_withNoClockNothingConfirms() {
        val s = armAnyway(10_000.0, withClock = false)
        s.onFix(away(5_000.0, takenAt = 1_000))
        assertEquals(AlarmTriggerMode.PENDING_ARRIVAL, s.mode())
        // The timeout runs on the fixes' own times instead.
        assertEquals(listOf(a), s.onFix(away(5_000.0, takenAt = 121_000)).fired())
        assertFalse(TriggerPolicy.confirms(away(5_000.0, takenAt = 0), 5_000.0, 10_000.0, 30_001))
        assertEquals(1_000.0, TriggerPolicy.confirmAccuracyM(10_000.0))
        assertEquals(100.0, TriggerPolicy.confirmAccuracyM(500.0))
    }

    @Test
    fun alarmsArmedAnywayMidTripTimeOutFromTheirOwnArming() {
        val s = TripSession.start(
            trip,
            TravelMode.RAIL,
            listOf(StopPlan(StopId("A"), "A", at(stopKm), listOf(AlarmPlan(AlarmId("A0"), 1_000.0)))),
            0,
            clock,
        ).first
        now = 50_000
        s.addStop(StopPlan(StopId("B"), "B", at(1.0), listOf(AlarmPlan(AlarmId("B0"), 5_000.0, triggerMode = AlarmTriggerMode.PENDING_ARRIVAL))), now)
        s.addAlarm(StopId("A"), AlarmId("A1"), 8_000.0, AlarmContent(), now, AlarmTriggerMode.PENDING_ARRIVAL)
        now = 60_000
        s.addAlarm(AlarmId("A2"), 9_000.0, triggerMode = AlarmTriggerMode.PENDING_ARRIVAL)
        fun modes() = s.alarms.associate { it.id.value to it.triggerMode }
        s.onTick(169_999)
        assertEquals(AlarmTriggerMode.PENDING_ARRIVAL, modes()["B0"])
        assertEquals(AlarmTriggerMode.PENDING_ARRIVAL, modes()["A1"])
        s.onTick(170_000)
        assertEquals(AlarmTriggerMode.RADIUS, modes()["B0"])
        assertEquals(AlarmTriggerMode.RADIUS, modes()["A1"])
        assertEquals(AlarmTriggerMode.PENDING_ARRIVAL, modes()["A2"])
        s.onTick(180_000)
        assertEquals(AlarmTriggerMode.RADIUS, modes()["A2"])
        assertEquals(AlarmTriggerMode.RADIUS, modes()["A0"])
    }

    // ---- R3 while pending uses the radius ----

    @Test
    fun r3_whilePendingUsesTheRadius() {
        // Walking: pending at 9.99 km after an inaccurate fix. As a radius alarm, 91 s of walking
        // brings the 10 km radius into reach; the 100 m arrival distance would not be.
        val s = armAnyway(10_000.0, TravelMode.WALK)
        now = 1_000
        s.onFix(away(9_990.0, accuracyM = 2_000.0))
        assertEquals(AlarmTriggerMode.PENDING_ARRIVAL, s.mode())
        val tick = s.onTick(92_000)
        assertEquals(AlarmTriggerMode.PENDING_ARRIVAL, s.mode(), "92 s: not yet timed out")
        assertTrue(tick.lost())
    }

    // ---- The invariant over random scripts ----

    /**
     * Apart from an alarm confirmed inside its radius by a qualifying fix, an R4 alarm never
     * fires later than a RADIUS alarm with the same radius would. Checked as: (1) it never fires
     * while pending; (2) it becomes ARRIVAL only on a fix that [TriggerPolicy.confirms]; (3) it
     * is never pending 120 s after arming; (4) once RADIUS, it has fired by any fix inside the
     * radius, as the twin RADIUS alarm has; (5) unless confirmed, whenever the twin has fired
     * and the R4 alarm has not, the R4 alarm is still within its pending window.
     */
    @Test
    fun theInvariantHoldsOverRandomScripts() {
        for (seed in 0 until 500) {
            val rnd = Random(seed)
            now = 0
            val radius = 500.0 + rnd.nextInt(8_000)
            val mode = TravelMode.entries[rnd.nextInt(4)]
            val r4 = armAnyway(radius, mode)
            val twin = TripSession.start(trip, Destination(at(stopKm), "Station"), mode, listOf(a to radius), 0, clock = clock).first
            var confirmed = false
            repeat(40) { n ->
                val step = "seed $seed (r=$radius, $mode) step $n"
                now += 1_000L * (1 + rnd.nextInt(30))
                val before = r4.mode()
                if (rnd.nextInt(4) == 0) {
                    val r = r4.onTick(now)
                    twin.onTick(now)
                    assertTrue(before != AlarmTriggerMode.PENDING_ARRIVAL || r.fired().isEmpty(), step)
                } else {
                    val d = rnd.nextDouble() * radius * 1.3
                    val f = away(d, takenAt = now - rnd.nextInt(60_000), accuracyM = 5.0 + rnd.nextDouble() * radius * 0.2)
                    val r = r4.onFix(f)
                    twin.onFix(f)
                    val after = r4.mode()
                    if (before == AlarmTriggerMode.PENDING_ARRIVAL && after == AlarmTriggerMode.PENDING_ARRIVAL) {
                        assertTrue(r.fired().isEmpty(), "$step: fired while pending")
                    }
                    if (before == AlarmTriggerMode.PENDING_ARRIVAL && after == AlarmTriggerMode.ARRIVAL) {
                        assertTrue(TriggerPolicy.confirms(f, d, radius, now), "$step: confirmed by a non-qualifying fix")
                    }
                    if (after == AlarmTriggerMode.ARRIVAL) confirmed = true
                    if (after == AlarmTriggerMode.RADIUS && d <= radius) {
                        assertTrue(r4.state() != AlarmState.ARMED, "$step: a RADIUS alarm inside its radius did not fire")
                    }
                }
                if (now >= TriggerPolicy.PENDING_TIMEOUT_MS) {
                    assertTrue(r4.mode() != AlarmTriggerMode.PENDING_ARRIVAL, "$step: still pending after 120 s")
                }
                if (!confirmed && twin.state() != AlarmState.ARMED && r4.state() == AlarmState.ARMED) {
                    assertTrue(
                        r4.mode() == AlarmTriggerMode.PENDING_ARRIVAL || r4.mode() == AlarmTriggerMode.RADIUS,
                        "$step: later than the twin outside the pending window",
                    )
                    if (r4.mode() == AlarmTriggerMode.PENDING_ARRIVAL) assertTrue(now < TriggerPolicy.PENDING_TIMEOUT_MS, step)
                }
            }
        }
    }
}
