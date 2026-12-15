package io.github.vedantjoshi23.kairos

import io.github.vedantjoshi23.kairos.core.kernel.AlarmId
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.core.kernel.TripId
import io.github.vedantjoshi23.kairos.feature.location.api.LocationFixDto
import io.github.vedantjoshi23.kairos.feature.routing.api.GuidanceStop
import io.github.vedantjoshi23.kairos.feature.routing.api.RouteMode
import io.github.vedantjoshi23.kairos.feature.routing.domain.BannerPrompt
import io.github.vedantjoshi23.kairos.feature.routing.domain.GuidanceAnswer
import io.github.vedantjoshi23.kairos.feature.routing.domain.GuidanceController
import io.github.vedantjoshi23.kairos.feature.routing.domain.GuidancePort
import io.github.vedantjoshi23.kairos.feature.routing.domain.GuidanceRoute
import io.github.vedantjoshi23.kairos.feature.routing.domain.GuidanceStep
import io.github.vedantjoshi23.kairos.feature.routing.domain.GuidanceVoice
import io.github.vedantjoshi23.kairos.feature.routing.domain.StepManeuver
import io.github.vedantjoshi23.kairos.feature.routing.domain.VoicePrompt
import io.github.vedantjoshi23.kairos.feature.trip.domain.AlarmPlan
import io.github.vedantjoshi23.kairos.feature.trip.domain.Fix
import io.github.vedantjoshi23.kairos.feature.trip.domain.FixSource
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopId
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopPlan
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import io.github.vedantjoshi23.kairos.feature.trip.domain.TripEffect
import io.github.vedantjoshi23.kairos.feature.trip.domain.TripEvent
import io.github.vedantjoshi23.kairos.feature.trip.domain.TripSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Law 2, absolute (FEAT-TURN-BY-TURN §3; ADR-0013): guidance never feeds, delays or dismisses an
 * alarm. The same trip is run under the same fixes with guidance off and with guidance on,
 * including guidance that fails in every way it can, and every effect of every fix must be
 * identical: the same AlarmFired events at the same fixes, the same alerts raised. The trip
 * session has no input from guidance, and this test is the proof that nothing in `app/` adds one.
 */
class GuidanceLawTest {
    private fun at(km: Double, eastKm: Double = 0.0) = LatLng(19.0 + km / 111.195, 72.87 + eastKm / 105.0)

    private val stopA = StopPlan(StopId("A"), "Grocer A", at(1.0), listOf(AlarmPlan(AlarmId("A0"), 500.0), AlarmPlan(AlarmId("A1"), 250.0)))
    private val stopB = StopPlan(StopId("B"), "Grocer B", at(2.0), listOf(AlarmPlan(AlarmId("B0"), 300.0)))
    private val guided = listOf(GuidanceStop(stopA.position, "Grocer A"), GuidanceStop(stopB.position, "Grocer B"))

    /** Walks from 100 m south of the start to 300 m past B, a fix every 5 s, with every seventh fix a kilometre off the line. */
    private fun fixes(): List<Fix> = (0..60).map { i ->
        Fix(at(i * 0.04 - 0.1, eastKm = if (i % 7 == 3) 1.0 else 0.0), 10.0, i * 5_000L, FixSource.GPS)
    }

    private class Voice(private val fails: Boolean) : GuidanceVoice {
        override val available = true
        var spoken = 0

        override fun speak(text: String) {
            check(!fails) { "voice failed" }
            spoken++
        }

        override fun stop() = Unit
    }

    private fun route(): GuidanceRoute {
        fun leg(l: Int, from: LatLng, to: LatLng) = listOf(
            GuidanceStep(l, "Road", StepManeuver("depart", null, "Head north"), listOf(from, to), listOf(VoicePrompt(1_100.0, "Head north"), VoicePrompt(100.0, "In 100 meters")), listOf(BannerPrompt(1_100.0, "Arrive", null, "arrive", null))),
            GuidanceStep(l, "Road", StepManeuver("arrive", null, "You have arrived"), listOf(to), emptyList(), emptyList()),
        )
        return GuidanceRoute(leg(0, at(-0.1), at(1.0)) + leg(1, at(1.0), at(2.0)), "Routing by FOSSGIS", null, null)
    }

    /** Every effect of every fix, in order. */
    private fun run(guidance: GuidanceController?, viaFeed: Boolean = false): List<List<TripEffect>> {
        val feed = guidance?.let { GuidanceFixFeed(it) }
        val (session, _) = TripSession.start(TripId("trip-1"), TravelMode.WALK, listOf(stopA, stopB), 0L)
        guidance?.startGuidance(at(-0.1), guided, RouteMode.WALK)
        return fixes().mapIndexed { i, fix ->
            guidance?.let {
                if (viaFeed) {
                    // The relay path (DIV-020): each fix arrives from the trip stream and again from the map; guidance gets it once.
                    val dto = LocationFixDto(fix.position, fix.accuracyM, fix.elapsedMs, fromNetwork = false)
                    feed?.offer(dto)
                    feed?.offer(dto)
                } else {
                    it.onFix(fix.position, fix.accuracyM)
                }
                if (i % 9 == 0) it.setAlarmRinging(i % 2 == 0)
                if (i % 11 == 0) it.setVoice(i % 2 == 0)
                if (i == 40) it.updateStops(guided.drop(1))
            }
            session.onFix(fix)
        }
    }

    private fun controller(port: GuidancePort, voice: GuidanceVoice, clock: () -> Long = { 0L }) =
        GuidanceController(port, voice, CoroutineScope(SupervisorJob() + Dispatchers.Unconfined), clock)

    private fun fired(effects: List<List<TripEffect>>) =
        effects.flatten().filterIsInstance<TripEffect.Publish>().map { it.event }.filterIsInstance<TripEvent.AlarmFired>().map { "${it.stopId?.value}/${it.alarmId.value}" }

    @Test fun guidanceOnOrOffGivesTheIdenticalEffectsAndAlarmFiredSequence() {
        val off = run(null)
        assertEquals(listOf("A/A0", "A/A1", "B/B0"), fired(off), "the baseline fires every alarm, in order")
        val on = run(controller({ _, _, _ -> GuidanceAnswer.Ok(route()) }, Voice(fails = false)))
        assertEquals(off, on)
        assertEquals(fired(off), fired(on))
    }

    @Test fun fixesRelayedFromTheTripStreamChangeNothingEither() {
        val off = run(null)
        val on = run(controller({ _, _, _ -> GuidanceAnswer.Ok(route()) }, Voice(fails = false)), viaFeed = true)
        assertEquals(off, on)
        assertEquals(fired(off), fired(on))
    }

    @Test fun guidanceThatFailsInEveryWayChangesNothing() {
        val off = run(null)
        val ports = listOf<GuidancePort>(
            GuidancePort { _, _, _ -> error("provider exploded") },
            GuidancePort { _, _, _ -> GuidanceAnswer.Busy(600) },
            GuidancePort { _, _, _ -> GuidanceAnswer.Offline },
            GuidancePort { _, _, _ -> awaitCancellation() },
        )
        ports.forEach { port -> assertEquals(off, run(controller(port, Voice(fails = false)))) }
        // A voice that throws is caught inside guidance ("Guidance stopped") and never reaches the trip.
        assertEquals(off, run(controller({ _, _, _ -> GuidanceAnswer.Ok(route()) }, Voice(fails = true))))
    }

    @Test fun aGuidanceControllerCannotReachTheTripSession() {
        // The wiring is one-way: guidance takes fixes and signals, and exposes only its own state.
        val methods = GuidanceController::class.java.methods.map { it.name }.toSet()
        assertTrue(methods.none { it.contains("alarm", ignoreCase = true) && it != "setAlarmRinging" })
        assertTrue(GuidanceController::class.java.declaredFields.none { it.type.name.contains("trip", ignoreCase = true) })
    }
}
