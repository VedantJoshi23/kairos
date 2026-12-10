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
 * The owner-proxy ruling on DIV-009's stale-fix edge, as revised: "Arm anyway" arms
 * PENDING_ARRIVAL, and the first trip fix after arming always resolves it. A confirming fix
 * (at most 30 s old on elapsed realtime, accuracy within max(100 m, 10% of the radius), and
 * distance + accuracy within the radius) makes it ARRIVAL; any other fix makes it RADIUS at
 * once, evaluated as RADIUS on that same fix, so a stale, inaccurate or near-edge fix inside
 * the radius rings there. With no fix at all, 120 s or a restart makes it RADIUS. While
 * pending, R3 treats it as a radius alarm.
 *
 * Invariant (the revised ruling, point 8): for any sequence of fixes, an R4 alarm never fires
 * later than a RADIUS alarm with the same radius fed the same fixes, except an alarm confirmed
 * as ARRIVAL by a qualifying fix. There is no pending window ([l_neverLaterThanARadiusAlarmUnlessConfirmed]).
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
    private fun List<TripEffect>.fired() = filterIsInstance<TripEffect.Publish>().map { it.event }.filterIsInstance<TripEvent.AlarmFired>().map { it.alarmId }
    private fun List<TripEffect>.lost() = filterIsInstance<TripEffect.Raise>().any { it.alert.kind == AlertKind.LOCATION_LOST }

    // ---- (a) a stale arming fix while actually just outside ----

    @Test
    fun a_staleArmingFixWhileActually50mOutside_theFirstFreshFixRevertsAndItFiresAtTheRadius() {
        // The arm form's stale fix put the user inside; the trip's first fix is fresh, 50 m outside.
        val s = armAnyway(10_000.0)
        assertEquals(AlarmTriggerMode.PENDING_ARRIVAL, s.mode())
        now = 5_000
        assertTrue(s.onFix(away(10_050.0)).fired().isEmpty())
        assertEquals(AlarmTriggerMode.RADIUS, s.mode())
        now = 10_000
        assertTrue(s.onFix(away(10_010.0)).fired().isEmpty())
        now = 15_000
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

    // ---- (c), (d), (j): a first fix inside that does not confirm rings on that fix ----

    @Test
    fun c_aFirstFixInsideWithAccuracyWorseThanTheBound_ringsOnThatFixAsRadius() {
        val s = armAnyway(10_000.0) // accuracy bound: max(100 m, 1 km) = 1 km
        now = 10_000
        assertEquals(listOf(a), s.onFix(away(5_000.0, accuracyM = 1_500.0)).fired())
        assertEquals(AlarmTriggerMode.RADIUS, s.mode())
    }

    @Test
    fun d_aFirstFixInsideWithDistancePlusAccuracyBeyondTheRadius_ringsOnThatFix() {
        val s = armAnyway(2_000.0) // accuracy bound: max(100 m, 200 m) = 200 m
        now = 1_000
        assertEquals(listOf(a), s.onFix(away(1_950.0, accuracyM = 100.0)).fired())
        assertEquals(AlarmTriggerMode.RADIUS, s.mode())
        // At the bound itself it confirms instead: 1 840 + 150 <= 2 000.
        now = 0
        val edge = armAnyway(2_000.0)
        assertTrue(edge.onFix(away(1_840.0, accuracyM = 150.0)).fired().isEmpty())
        assertEquals(AlarmTriggerMode.ARRIVAL, edge.mode())
    }

    @Test
    fun j_aStaleFirstFixInside_ringsOnThatFix() {
        val s = armAnyway(10_000.0)
        now = 40_000
        assertEquals(listOf(a), s.onFix(away(9_900.0, takenAt = 0)).fired(), "40 s old: RADIUS, inside, rings")
        assertEquals(AlarmTriggerMode.RADIUS, s.mode())
    }

    // ---- (k) no fix for 120 s ----

    @Test
    fun k_noFixFor120s_becomesRadiusWithoutRinging_andTheFirstFixInsideRings() {
        val s = armAnyway(10_000.0)
        now = 119_999
        assertTrue(s.onTick(now).fired().isEmpty())
        assertEquals(AlarmTriggerMode.PENDING_ARRIVAL, s.mode())
        now = 120_000
        assertTrue(s.onTick(now).fired().isEmpty(), "the timeout itself does not ring")
        assertEquals(AlarmTriggerMode.RADIUS, s.mode())
        now = 125_000
        assertTrue(s.onFix(away(10_200.0)).fired().isEmpty(), "outside")
        now = 130_000
        assertEquals(listOf(a), s.onFix(away(9_000.0)).fired())
    }

    @Test
    fun k_aFirstFixAfterTheTimeoutWithNoTickBetween_isRadiusEvenIfItWouldConfirm() {
        val s = armAnyway(10_000.0)
        now = 130_000
        assertEquals(listOf(a), s.onFix(away(5_000.0)).fired())
        assertEquals(AlarmTriggerMode.RADIUS, s.mode())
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
        val s = armAnyway(10_000.0) // no fix yet: still pending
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
        assertEquals(listOf(a), stale.onFix(away(5_000.0, takenAt = 0)).fired())
        assertEquals(AlarmTriggerMode.RADIUS, stale.mode())

        now = 0
        val future = armAnyway(10_000.0)
        assertEquals(listOf(a), future.onFix(away(5_000.0, takenAt = 5_000)).fired(), "a fix from the future is not trusted")
        assertEquals(AlarmTriggerMode.RADIUS, future.mode())
    }

    @Test
    fun i_withNoClockNothingConfirms() {
        val s = armAnyway(10_000.0, withClock = false)
        assertEquals(listOf(a), s.onFix(away(5_000.0, takenAt = 1_000)).fired())
        assertEquals(AlarmTriggerMode.RADIUS, s.mode())
        assertFalse(TriggerPolicy.confirms(away(5_000.0, takenAt = 0), 5_000.0, 10_000.0, 30_001))
        assertEquals(1_000.0, TriggerPolicy.confirmAccuracyM(10_000.0))
        assertEquals(100.0, TriggerPolicy.confirmAccuracyM(500.0))
        val radius = Alarm(a, 1_000.0)
        assertEquals(AlarmTriggerMode.RADIUS, TriggerPolicy.resolvePending(radius, away(0.0), 0.0, 0, 0))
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
    fun r3_whilePendingBehavesAsARadiusAlarm() {
        // No fix yet: the same uncertain R3 alert a radius alarm raises after the grace period.
        val pending = armAnyway(10_000.0, TravelMode.WALK)
        val radius = TripSession.start(trip, Destination(at(stopKm), "Station"), TravelMode.WALK, listOf(a to 10_000.0), 0, clock = clock).first
        val p = pending.onTick(91_000)
        assertEquals(AlarmTriggerMode.PENDING_ARRIVAL, pending.mode())
        assertEquals(radius.onTick(91_000), p)
        assertTrue(p.lost())
        assertEquals(10_000.0, TriggerPolicy.triggerDistanceM(pending.alarms.single(), 100.0))
    }

    // ---- (l) never later than a RADIUS alarm, unless confirmed ----

    /**
     * For any sequence of fixes (positions, ages, accuracies and gaps, ticks between), an R4
     * alarm never fires later than a RADIUS alarm with the same radius fed the same fixes,
     * except one confirmed as ARRIVAL by a qualifying first fix. Also: it becomes ARRIVAL only
     * on a fix that [TriggerPolicy.confirms], and the first fix always resolves it.
     */
    @Test
    fun l_neverLaterThanARadiusAlarmUnlessConfirmed() {
        val confirmedRuns = (0 until 1_000).count { seed -> runScript(seed) }
        assertTrue(confirmedRuns in 20..980, "the scripts exercise both confirmed and unconfirmed alarms ($confirmedRuns)")
    }

    /** One seeded script for [l_neverLaterThanARadiusAlarmUnlessConfirmed]; true if its first fix confirmed the alarm. */
    private fun runScript(seed: Int): Boolean {
        val rnd = Random(seed)
        now = 0
        val radius = 200.0 + rnd.nextInt(10_000)
        val mode = TravelMode.entries[rnd.nextInt(4)]
        val r4 = armAnyway(radius, mode)
        val twin = TripSession.start(trip, Destination(at(stopKm), "Station"), mode, listOf(a to radius), 0, clock = clock).first
        var confirmed = false
        var r4Fired = Int.MAX_VALUE
        var twinFired = Int.MAX_VALUE
        repeat(40) { n ->
            val step = "seed $seed (r=$radius, $mode) step $n"
            // Gaps from 1 s to over 2 min, so the timeout is sometimes reached before any fix.
            now += 1_000L * (1 + rnd.nextInt(if (rnd.nextInt(5) == 0) 150 else 20))
            val (rf, tf) = if (rnd.nextInt(4) == 0) {
                r4.onTick(now) to twin.onTick(now)
            } else {
                val (f, d) = randomFix(rnd, radius)
                val before = r4.mode()
                val r = r4.onFix(f)
                if (before == AlarmTriggerMode.PENDING_ARRIVAL) confirmed = checkFirstFix(r4, f, d, radius, step)
                r to twin.onFix(f)
            }
            if (rf.fired().isNotEmpty()) r4Fired = minOf(r4Fired, n)
            if (tf.fired().isNotEmpty()) twinFired = minOf(twinFired, n)
            assertTrue(confirmed || r4Fired <= twinFired, "$step: later than the RADIUS alarm")
        }
        return confirmed
    }

    /** A fix anywhere from the stop to 1.4 radii out, up to 90 s old, with accuracy up to a quarter of the radius. */
    private fun randomFix(rnd: Random, radius: Double): Pair<Fix, Double> {
        val d = rnd.nextDouble() * radius * 1.4
        val age = if (rnd.nextBoolean()) rnd.nextInt(30_001) else rnd.nextInt(90_000)
        return away(d, takenAt = now - age, accuracyM = 1.0 + rnd.nextDouble() * radius * 0.25) to d
    }

    /** The first fix always resolves a pending alarm, and only a qualifying one confirms it. Returns whether it confirmed. */
    private fun checkFirstFix(r4: TripSession, f: Fix, d: Double, radius: Double, step: String): Boolean {
        assertTrue(r4.mode() != AlarmTriggerMode.PENDING_ARRIVAL, "$step: the first fix did not resolve it")
        val confirmed = r4.mode() == AlarmTriggerMode.ARRIVAL
        if (confirmed) assertTrue(TriggerPolicy.confirms(f, d, radius, now), "$step: confirmed by a non-qualifying fix")
        return confirmed
    }
}
