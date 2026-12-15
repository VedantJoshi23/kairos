package io.github.vedantjoshi23.kairos.feature.routing.domain

import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.routing.api.GuidancePhase
import io.github.vedantjoshi23.kairos.feature.routing.api.RouteMode
import io.github.vedantjoshi23.kairos.feature.routing.api.VoiceStatus
import io.github.vedantjoshi23.kairos.feature.routing.domain.TestRoutes.p
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GuidanceControllerTest {
    private class Call(val origin: LatLng, val stops: List<LatLng>, val profile: String)

    private val calls = mutableListOf<Call>()
    private val answers = ArrayDeque<GuidanceAnswer>()
    private var now = 1_000_000L
    private val voice = FakeVoice()
    private val port = GuidancePort { origin, stops, profile ->
        calls += Call(origin, stops, profile)
        answers.removeFirstOrNull() ?: GuidanceAnswer.Ok(TestRoutes.route)
    }
    private val controller = GuidanceController(port, voice, CoroutineScope(SupervisorJob() + Dispatchers.Unconfined), { now })
    private val state get() = controller.guidance.value

    private fun start(mode: RouteMode = RouteMode.WALK) = controller.startGuidance(p(0.0, 0.0), TestRoutes.stops, mode)

    /** A started route, then 31 s: past the 30 s gap, so the next confirmed off-route may ask. */
    private fun startAndWait() {
        start()
        now += 31_000
    }

    private fun offRoute(times: Int = 2) = repeat(times) { fix(200.0 + it * 10, 200.0) }

    private fun fix(east: Double, north: Double, accuracy: Double = 5.0) = controller.onFix(p(east, north), accuracy)

    @Test fun startAsksOnceWithTheProfileAndOnlyPositions() {
        start()
        assertEquals(1, calls.size)
        assertEquals("foot", calls[0].profile)
        assertEquals(TestRoutes.stops.map { it.position }, calls[0].stops)
        assertEquals(p(0.0, 0.0), calls[0].origin)
        assertEquals(GuidancePhase.GUIDING, state.phase)
    }

    @Test fun theBannerShowsTheNextManeuverAndTheRouteCredit() {
        start()
        fix(100.0, 0.0)
        val b = assertNotNull(state.banner)
        assertEquals("300 m", b.distanceText)
        assertEquals("Turn left onto Park Road", b.primary)
        assertEquals("Park Road", b.secondary)
        assertEquals("Then You have arrived at your destination", b.then)
        assertEquals(-90, b.icon.turnDegrees)
        assertTrue(b.canSkipStop)
        assertEquals("Turn left onto Park Road. Park Road", b.announcement)
        assertEquals("Routing by FOSSGIS", state.attribution)
        assertEquals("https://www.openstreetmap.org/fixthemap", state.fixTheMapUrl)
        assertEquals(4, state.line.size)
        assertNotNull(state.headingDeg)
    }

    @Test fun profilesFollowTheMode() {
        start(RouteMode.CYCLE)
        assertEquals("bike", calls.last().profile)
        start(RouteMode.DRIVE)
        assertEquals("car", calls.last().profile)
    }

    @Test fun railAsksNothingAndSaysSo() {
        start(RouteMode.RAIL)
        assertEquals(0, calls.size)
        assertEquals(GuidancePhase.FAILED, state.phase)
        assertEquals(GuidanceText.RAIL, state.notice)
    }

    @Test fun noStopsStartsNothing() {
        controller.startGuidance(p(0.0, 0.0), emptyList(), RouteMode.WALK)
        assertEquals(0, calls.size)
        assertEquals(GuidancePhase.OFF, state.phase)
    }

    @Test fun voiceSpeaksEachPromptOnceAsItComesInRange() {
        start()
        fix(0.0, 0.0)
        fix(20.0, 0.0)
        assertEquals(listOf("Head east on Marine Drive"), voice.spoken)
        fix(310.0, 0.0)
        fix(320.0, 0.0)
        assertEquals(listOf("Head east on Marine Drive", "In 100 meters, turn left onto Park Road"), voice.spoken)
    }

    @Test fun mutingSilencesAndKeepsTheBanner() {
        controller.setVoice(false)
        assertEquals(VoiceStatus.MUTED, state.voice)
        assertTrue(voice.stops > 0)
        start()
        fix(0.0, 0.0)
        assertEquals(VoiceStatus.MUTED, state.voice)
        assertTrue(voice.spoken.isEmpty())
        assertNotNull(state.banner)
        controller.setVoice(true)
        assertEquals(VoiceStatus.ON, state.voice)
    }

    @Test fun anAlarmSilencesTheVoiceAtOnce() {
        start()
        assertEquals(listOf("Head east on Marine Drive"), voice.spoken)
        val before = voice.stops
        controller.setAlarmRinging(true)
        assertEquals(before + 1, voice.stops)
        fix(310.0, 0.0)
        assertEquals(listOf("Head east on Marine Drive"), voice.spoken)
    }

    @Test fun anAlarmsPromptsAreDroppedNotQueued() {
        controller.setAlarmRinging(true)
        assertEquals(1, voice.stops)
        start()
        fix(310.0, 0.0)
        assertTrue(voice.spoken.isEmpty())
        assertNotNull(state.banner)
        controller.setAlarmRinging(false)
        fix(320.0, 0.0)
        assertTrue(voice.spoken.isEmpty())
        fix(400.0, 100.0)
        assertEquals(listOf("In 100 meters, you will arrive"), voice.spoken)
    }

    @Test fun anAlarmThatRingsBeforeStartingKeepsTheFirstPromptQuiet() {
        controller.setAlarmRinging(true)
        start()
        assertTrue(voice.spoken.isEmpty())
    }

    @Test fun aPhoneWithNoVoiceShowsVoiceUnavailableAndStaysVisual() {
        voice.present = false
        start()
        fix(0.0, 0.0)
        assertEquals(VoiceStatus.UNAVAILABLE, state.voice)
        assertNotNull(state.banner)
    }

    @Test fun reachingTheStopSaysArrivingAtItsLabelOnce() {
        start()
        fix(400.0, 140.0)
        fix(400.0, 145.0)
        assertEquals(GuidancePhase.ARRIVED, state.phase)
        assertEquals("Arriving at Grocer A", state.banner?.primary)
        assertEquals(listOf("Arriving at Grocer A"), voice.spoken.filter { it.startsWith("Arriving") })
    }

    @Test fun nextStopSkipsToTheNextLegAndAsksNothing() {
        start()
        fix(400.0, 145.0)
        controller.nextStop()
        assertEquals(1, calls.size)
        assertEquals("Arrive at your destination", state.banner?.primary)
        controller.nextStop()
        assertEquals(GuidancePhase.OFF, state.phase)
    }

    @Test fun twoOffRouteFixesAskForAReroute() {
        startAndWait()
        fix(200.0, 200.0)
        assertEquals(1, calls.size)
        fix(210.0, 210.0)
        assertEquals(2, calls.size)
        assertEquals(p(210.0, 210.0), calls[1].origin)
    }

    @Test fun aRerouteRightAfterTheStartWaitsForTheThirtySecondGap() {
        start()
        offRoute()
        assertEquals(1, calls.size)
        assertTrue(assertNotNull(state.notice).startsWith("Reroute paused"))
    }

    @Test fun aSingleOffRouteFixAsksNothing() {
        startAndWait()
        fix(200.0, 200.0)
        fix(200.0, 0.0)
        fix(200.0, 200.0)
        assertEquals(1, calls.size)
    }

    @Test fun reroutesAreAtLeastThirtySecondsApartAndShowReroutePaused() {
        startAndWait()
        offRoute()
        assertEquals(2, calls.size)
        now += 10_000
        fix(220.0, 200.0)
        fix(225.0, 200.0)
        assertEquals(2, calls.size)
        val notice = assertNotNull(state.notice)
        assertTrue(notice.startsWith("Reroute paused. Follow the line or head to Grocer A ("), notice)
        assertTrue(notice.endsWith(" straight-line)"), notice)
        assertNotNull(state.banner)
        assertTrue(state.line.isNotEmpty())
        now += 21_000
        fix(230.0, 200.0)
        assertEquals(3, calls.size)
    }

    @Test fun retryAfterIsHonouredAndTheLastRouteStaysDrawn() {
        startAndWait()
        answers += GuidanceAnswer.Busy(120)
        offRoute()
        assertEquals(2, calls.size)
        assertTrue(assertNotNull(state.notice).startsWith("Reroute paused"))
        assertEquals(4, state.line.size)
        now += 100_000
        fix(220.0, 200.0)
        assertEquals(2, calls.size)
        now += 21_000
        fix(230.0, 200.0)
        assertEquals(3, calls.size)
    }

    @Test fun aBusyAnswerWithNoRetryAfterWaitsAtLeastTheGap() {
        startAndWait()
        answers += GuidanceAnswer.Busy(null)
        offRoute()
        now += 29_000
        fix(220.0, 200.0)
        assertEquals(2, calls.size)
        now += 2_000
        fix(230.0, 200.0)
        assertEquals(3, calls.size)
    }

    @Test fun backOnTheRouteTheNoticeGoes() {
        startAndWait()
        answers += GuidanceAnswer.Busy(null)
        offRoute()
        now += 5_000
        fix(220.0, 200.0)
        assertNotNull(state.notice)
        fix(220.0, 0.0)
        assertNull(state.notice)
    }

    @Test fun aNewRouteAfterAReroutePlacesTheUserOnIt() {
        startAndWait()
        offRoute()
        assertEquals(2, calls.size)
        assertEquals(GuidancePhase.GUIDING, state.phase)
        assertNull(state.notice)
    }

    @Test fun theHourlyCapStopsRequestsAfterThirty() {
        repeat(30) { start() }
        assertEquals(30, calls.size)
        start()
        assertEquals(30, calls.size)
        assertEquals(GuidancePhase.FAILED, state.phase)
        assertEquals(GuidanceText.PAUSED_START, state.notice)
        now += 3_601_000
        start()
        assertEquals(31, calls.size)
    }

    @Test fun offlineAtTheStartSaysItNeedsAConnection() {
        answers += GuidanceAnswer.Offline
        start()
        assertEquals(GuidancePhase.FAILED, state.phase)
        assertEquals("Guidance needs a connection to start. Your alarms are still armed.", state.notice)
        assertNull(state.banner)
    }

    @Test fun offlineWhileGuidingKeepsTheLastRouteAndSaysNoReroute() {
        startAndWait()
        answers += GuidanceAnswer.Offline
        offRoute()
        assertEquals("No reroute while offline", state.notice)
        assertEquals(GuidancePhase.GUIDING, state.phase)
        assertEquals(4, state.line.size)
        assertNotNull(state.banner)
    }

    @Test fun noRoadRouteSaysWhichStop() {
        answers += GuidanceAnswer.NoRoute
        start()
        assertEquals("No road route to Grocer A", state.notice)
        assertEquals(GuidancePhase.FAILED, state.phase)
    }

    @Test fun noRoadRouteMidTripKeepsTheRoute() {
        startAndWait()
        answers += GuidanceAnswer.NoRoute
        offRoute()
        assertEquals("No road route to Grocer A", state.notice)
        assertNotNull(state.banner)
    }

    @Test fun aFailedOrUnreadableAnswerAtTheStartIsPausedNotACrash() {
        answers += GuidanceAnswer.Failed
        start()
        assertEquals(GuidanceText.PAUSED_START, state.notice)
        answers += GuidanceAnswer.Ok(GuidanceRoute(emptyList(), "", null, null))
        start()
        assertEquals(GuidanceText.PAUSED_START, state.notice)
    }

    @Test fun aPortThatThrowsIsAFailedAnswer() {
        val c = GuidanceController({ _, _, _ -> error("boom") }, voice, CoroutineScope(SupervisorJob() + Dispatchers.Unconfined), { now })
        c.startGuidance(p(0.0, 0.0), TestRoutes.stops, RouteMode.WALK)
        assertEquals(GuidancePhase.FAILED, c.guidance.value.phase)
        assertEquals(GuidanceText.PAUSED_START, c.guidance.value.notice)
    }

    @Test fun aFailureInsideGuidanceStopsItWithARestartAndNeverEscapes() {
        start()
        voice.failOnSpeak = true
        fix(310.0, 0.0)
        assertEquals(GuidancePhase.FAILED, state.phase)
        assertEquals("Guidance stopped", state.notice)
        assertTrue(state.canRestart)
        voice.failOnSpeak = false
        start()
        assertEquals(GuidancePhase.GUIDING, state.phase)
    }

    @Test fun stoppingClearsEverythingAndSilencesTheVoice() {
        start()
        fix(0.0, 0.0)
        val before = voice.stops
        controller.stopGuidance()
        assertEquals(GuidancePhase.OFF, state.phase)
        assertNull(state.banner)
        assertTrue(state.line.isEmpty())
        assertTrue(voice.stops > before)
        fix(10.0, 0.0)
        assertEquals(GuidancePhase.OFF, state.phase)
    }

    @Test fun fixesBeforeAnyRouteDoNothing() {
        fix(0.0, 0.0)
        assertEquals(GuidancePhase.OFF, state.phase)
        assertEquals(0, calls.size)
    }

    @Test fun aDoneStopMovesOnWithoutAskingAgain() {
        start()
        fix(400.0, 145.0)
        controller.updateStops(listOf(TestRoutes.stopB))
        assertEquals(1, calls.size)
        assertEquals("Arrive at your destination", state.banner?.primary)
    }

    @Test fun stopsThatNoLongerMatchAskForANewRoute() {
        start()
        val extra = TestRoutes.stops + io.github.vedantjoshi23.kairos.feature.routing.api.GuidanceStop(p(0.0, 500.0), "Grocer C")
        controller.updateStops(extra)
        assertEquals(2, calls.size)
        assertEquals(3, calls[1].stops.size)
    }

    @Test fun noStopsLeftEndsGuidanceAndAnUnchangedListAsksNothing() {
        start()
        controller.updateStops(TestRoutes.stops)
        assertEquals(1, calls.size)
        controller.updateStops(emptyList())
        assertEquals(GuidancePhase.OFF, state.phase)
        controller.updateStops(TestRoutes.stops)
        assertEquals(1, calls.size)
    }

    @Test fun aSkippedStopStaysSkippedWhenTheTripReportsItAgain() {
        start()
        controller.nextStop()
        controller.updateStops(TestRoutes.stops)
        assertEquals(1, calls.size)
        assertEquals("Arrive at your destination", state.banner?.primary)
    }

    @Test fun changingToRailStopsAndAnotherProfileAsksAgain() {
        start()
        controller.changeMode(RouteMode.WALK)
        assertEquals(1, calls.size)
        controller.changeMode(RouteMode.DRIVE)
        assertEquals(2, calls.size)
        assertEquals("car", calls[1].profile)
        controller.changeMode(RouteMode.RAIL)
        assertEquals(GuidancePhase.OFF, state.phase)
        controller.changeMode(RouteMode.WALK)
        assertEquals(2, calls.size)
    }
}
