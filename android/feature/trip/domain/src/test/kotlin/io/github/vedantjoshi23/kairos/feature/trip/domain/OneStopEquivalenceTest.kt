package io.github.vedantjoshi23.kairos.feature.trip.domain

import io.github.vedantjoshi23.kairos.core.kernel.AlarmId
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.core.kernel.TripId
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * ADR-0011 point 6 and FEAT-ERRAND-TRIP §3: a one-stop errand behaves exactly as the
 * single-destination trip did. Each scenario drives the multi-stop engine and the pre-E2
 * engine ([LegacyTripSession], a frozen copy) with the same seeded inputs and compares every
 * effect, every alert's ring and the state after every step. The only extra output allowed
 * is the new StopDone event, which the old engine had no concept of.
 */
class OneStopEquivalenceTest {
    private val dest = Destination(LatLng(19.0760, 72.8777), "Mumbai Central")

    private fun at(kmNorth: Double, kmEast: Double) = LatLng(
        dest.position.lat + kmNorth / 111.195,
        dest.position.lon + kmEast / (111.195 * Math.cos(Math.toRadians(dest.position.lat))),
    )

    private fun List<TripEffect>.withoutStopEvents() = filterNot {
        it is TripEffect.Publish && (it.event is TripEvent.StopDone || it.event is TripEvent.StopAdded || it.event is TripEvent.StopRemoved)
    }

    private fun assertSameEffects(step: String, old: List<TripEffect>, new: List<TripEffect>) {
        assertEquals(old, new.withoutStopEvents(), step)
        // The ring is not part of an alert's identity, so compare it separately.
        val oldRings = old.filterIsInstance<TripEffect.Raise>().map { it.alert.ring }
        val newRings = new.filterIsInstance<TripEffect.Raise>().map { it.alert.ring }
        assertEquals(oldRings, newRings, "$step: rings")
        // The only stop event a one-stop trip can publish is StopDone.
        assertTrue(new.filterIsInstance<TripEffect.Publish>().none { it.event is TripEvent.StopAdded || it.event is TripEvent.StopRemoved }, step)
    }

    private fun assertSameState(step: String, old: LegacyTripSession, new: TripSession) {
        assertEquals(old.alarms, new.alarms, "$step: alarms")
        assertEquals(old.ended, new.ended, "$step: ended")
        assertEquals(old.lastFix, new.lastFix, "$step: lastFix")
        assertEquals(old.lastKnownDistanceM, new.lastKnownDistanceM, "$step: distance")
        assertEquals(old.arrivalDistanceM, new.arrivalDistanceM, "$step: arrival distance")
        assertEquals(old.lastProgressElapsedMs, new.lastProgressElapsedMs, "$step: progress")
        assertEquals(old.hasActiveAlarm, new.hasActiveAlarm, "$step: active")
        assertEquals(old.destination, new.destination, "$step: destination")
        val hb = Heartbeat(1, 2, 3)
        assertEquals(old.bootRecord(hb), new.bootRecord(hb), "$step: boot record")
    }

    /** One seeded scenario: random fixes, ticks, snoozes, dismissals, added alarms, acks and ends. */
    private fun runScenario(seed: Int) {
        val rnd = Random(seed)
        val trip = TripId("t$seed")
        val mode = TravelMode.entries[rnd.nextInt(TravelMode.entries.size)]
        val alarmCount = 1 + rnd.nextInt(3)
        val alarms = (0 until alarmCount).map { AlarmId("a$it") to (200.0 + rnd.nextInt(15_000)) }
        val contents = alarms.associate { (id, _) ->
            id to if (rnd.nextBoolean()) AlarmContent.of("Name ${id.value}", "Note", ToneRef.Bundled(BundledTone.CHIME), VibrationPatternId.HEARTBEAT) else AlarmContent()
        }
        var (old, oldStart) = LegacyTripSession.start(trip, dest, mode, alarms, 0, contents)
        var (new, newStart) = TripSession.start(trip, dest, mode, alarms, 0, contents)
        assertSameEffects("seed $seed start", oldStart, newStart)
        assertEquals(1, new.stops.size)

        var t = 0L
        var extra = 0
        repeat(80) { n ->
            val step = "seed $seed step $n"
            t += 1_000L * (1 + rnd.nextInt(240))
            val ids = old.alarms.map { it.id }
            val (o, w) = when (rnd.nextInt(12)) {
                in 0..4 -> {
                    val km = rnd.nextDouble() * 20.0
                    val fix = Fix(at(km * (if (rnd.nextBoolean()) 1 else -1), rnd.nextDouble() * 2.0), 10.0, t, FixSource.GPS)
                    old.onFix(fix) to new.onFix(fix)
                }
                in 5..6 -> {
                    // Sometimes jump far ahead, so snoozes expire and R3 and R24 can trigger.
                    if (rnd.nextBoolean()) t += TripSession.STALE_AFTER_MS / 2
                    old.onTick(t) to new.onTick(t)
                }
                7 -> ids[rnd.nextInt(ids.size)].let { old.snooze(it, t) to new.snooze(it, t) }
                8 -> ids[rnd.nextInt(ids.size)].let { old.dismiss(it) to new.dismiss(it, t) }
                9 -> {
                    val id = AlarmId("x${extra++}")
                    val radius = 200.0 + rnd.nextInt(10_000)
                    old.addAlarm(id, radius) to new.addAlarm(id, radius)
                }
                10 -> AlertKind.entries[rnd.nextInt(AlertKind.entries.size)].let { old.acknowledge(it) to new.acknowledge(it) }
                else -> if (rnd.nextInt(6) == 0) old.end() to new.end() else old.onTick(t) to new.onTick(t)
            }
            assertSameEffects(step, o, w)
            assertSameState(step, old, new)
            // Every alarm event and arrival alert names the one stop.
            val stopId = TripSession.singleStopId(trip)
            w.filterIsInstance<TripEffect.Raise>().filter { it.alert.kind == AlertKind.ARRIVAL }.forEach { assertEquals(stopId, it.alert.stopId, step) }
            w.filterIsInstance<TripEffect.Publish>().map { it.event }.forEach { e ->
                when (e) {
                    is TripEvent.AlarmFired -> assertEquals(stopId, e.stopId, step)
                    is TripEvent.AlarmDismissed -> assertEquals(stopId, e.stopId, step)
                    is TripEvent.AlarmSnoozed -> assertEquals(stopId, e.stopId, step)
                    is TripEvent.ArrivalReached -> assertEquals(stopId, e.stopId, step)
                    is TripEvent.StopDone -> assertEquals(stopId, e.stopId, step)
                    else -> Unit
                }
            }
            // A restart in the middle: both resume the same way from the same stored alarms.
            if (!old.ended && old.hasActiveAlarm && rnd.nextInt(15) == 0) {
                val stored = old.alarms
                val (o2, oe) = LegacyTripSession.restore(trip, dest, mode, stored, t)
                val (n2, ne) = TripSession.restore(trip, dest, mode, stored, t)
                assertSameEffects("$step restore", oe, ne)
                old = o2
                new = n2
                assertSameState("$step restored", old, new)
            }
        }
    }

    @Test
    fun aOneStopErrandFiresExactlyLikeTheSingleDestinationTrip() {
        for (seed in 1..400) runScenario(seed)
    }

    @Test
    fun theSlice1ScenarioIsIdentical() {
        // The owner's example: 10 km and 2 km alarms by rail, approach, snooze, dismiss both.
        val trip = TripId("t1")
        val alarms = listOf(AlarmId("wake") to 10_000.0, AlarmId("ready") to 2_000.0)
        val (old, _) = LegacyTripSession.start(trip, dest, TravelMode.RAIL, alarms, 0)
        val (new, _) = TripSession.start(trip, dest, TravelMode.RAIL, alarms, 0)
        val steps: List<Pair<(LegacyTripSession) -> List<TripEffect>, (TripSession) -> List<TripEffect>>> = listOf(
            { s: LegacyTripSession -> s.onFix(Fix(at(14.0, 0.0), 10.0, 0, FixSource.GPS)) } to { s: TripSession -> s.onFix(Fix(at(14.0, 0.0), 10.0, 0, FixSource.GPS)) },
            { s: LegacyTripSession -> s.onFix(Fix(at(9.0, 0.0), 10.0, 60_000, FixSource.GPS)) } to { s: TripSession -> s.onFix(Fix(at(9.0, 0.0), 10.0, 60_000, FixSource.GPS)) },
            { s: LegacyTripSession -> s.snooze(AlarmId("wake"), 61_000) } to { s: TripSession -> s.snooze(AlarmId("wake"), 61_000) },
            { s: LegacyTripSession -> s.onTick(61_000 + TripSession.SNOOZE_MS) } to { s: TripSession -> s.onTick(61_000 + TripSession.SNOOZE_MS) },
            { s: LegacyTripSession -> s.dismiss(AlarmId("wake")) } to { s: TripSession -> s.dismiss(AlarmId("wake"), 200_000) },
            { s: LegacyTripSession -> s.onFix(Fix(at(0.4, 0.0), 10.0, 300_000, FixSource.GPS)) } to { s: TripSession -> s.onFix(Fix(at(0.4, 0.0), 10.0, 300_000, FixSource.GPS)) },
            { s: LegacyTripSession -> s.dismiss(AlarmId("ready")) } to { s: TripSession -> s.dismiss(AlarmId("ready"), 310_000) },
        )
        steps.forEachIndexed { i, (o, n) ->
            assertSameEffects("step $i", o(old), n(new))
            assertSameState("step $i", old, new)
        }
        assertTrue(new.ended)
        assertEquals(StopState.DONE, new.stops.single().state)
    }
}
