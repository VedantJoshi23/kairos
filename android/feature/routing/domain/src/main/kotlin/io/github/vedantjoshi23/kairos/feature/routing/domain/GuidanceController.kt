package io.github.vedantjoshi23.kairos.feature.routing.domain

import io.github.vedantjoshi23.kairos.core.kernel.Geo
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.routing.api.GuidanceApi
import io.github.vedantjoshi23.kairos.feature.routing.api.GuidancePhase
import io.github.vedantjoshi23.kairos.feature.routing.api.GuidanceState
import io.github.vedantjoshi23.kairos.feature.routing.api.GuidanceStop
import io.github.vedantjoshi23.kairos.feature.routing.api.RouteMode
import io.github.vedantjoshi23.kairos.feature.routing.api.VoiceStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * BC7 guidance (FEAT-TURN-BY-TURN; ADR-0013). It follows the route the gateway gave, from the
 * fixes the app hands it, and asks again only on a confirmed off-route (two fixes in a row), at
 * most once every 30 s and 30 times an hour, waiting out any Retry-After. It reads no location,
 * starts nothing, and nothing in it reaches the trip engine or an alarm (Laws 1, 2 and 3): the
 * trip's [io.github.vedantjoshi23.kairos.feature.routing.api.GuidanceApi] has no way in.
 * Rail asks nothing (ADR-0014). A failure in here is caught and shown as "Guidance stopped"
 * with a restart, never allowed out (STD-CODE rule 5). Everything runs on the caller's thread
 * ([scope] should be the main one); only [port] waits on the network.
 */
@Suppress("TooManyFunctions") // GuidanceApi's eight calls, then the few helpers they share
class GuidanceController(
    private val port: GuidancePort,
    voice: GuidanceVoice,
    private val scope: CoroutineScope,
    private val nowMs: () -> Long,
) : GuidanceApi {
    private val gate = RerouteGate(nowMs)
    private val speaker = GuidanceSpeaker(voice)
    private val state = MutableStateFlow(GuidanceState())
    override val guidance: StateFlow<GuidanceState> = state

    private var profile = ""
    private var stops: List<GuidanceStop> = emptyList()
    private var skipped: Set<LatLng> = emptySet()
    private var session: GuidanceSession? = null
    private var lastFix: LatLng? = null
    private var lastFrame: GuidanceFrame? = null
    private var offStreak = 0
    private var notice: String? = null
    private var generation = 0
    private var inFlight = false
    private var job: Job? = null

    override fun startGuidance(origin: LatLng, stops: List<GuidanceStop>, mode: RouteMode) {
        reset()
        val name = GatewayRouting.profileOf(mode)
        when {
            name == null -> state.value = GuidanceState(phase = GuidancePhase.FAILED, notice = GuidanceText.RAIL, voice = voiceStatus())
            stops.isEmpty() -> Unit
            else -> {
                profile = name
                this.stops = stops
                lastFix = origin
                request(userAction = true)
            }
        }
    }

    override fun onFix(position: LatLng, accuracyM: Double) {
        val s = session
        lastFix = position
        if (s == null) return
        try {
            val frame = s.engine.update(position, accuracyM)
            lastFrame = frame
            offStreak = if (frame.offRoute) offStreak + 1 else 0
            if (!frame.offRoute) notice = null
            if (offStreak >= CONFIRM_FIXES) request(userAction = false)
            s.due(frame).forEach(speaker::say)
            publish()
        } catch (ignored: Exception) {
            crash()
        }
    }

    override fun updateStops(stops: List<GuidanceStop>) {
        val s = session
        if (!state.value.running && !inFlight) return
        this.stops = stops.filterNot { it.position in skipped }
        when {
            this.stops.isEmpty() -> reset()
            s != null && endsWith(s.routeStops, this.stops) -> {
                s.engine.alignLeg(s.routeStops.size - this.stops.size)
                lastFrame = lastFix?.let { s.engine.update(it, 0.0) }
                publish()
            }
            else -> request(userAction = true)
        }
    }

    override fun changeMode(mode: RouteMode) {
        val name = GatewayRouting.profileOf(mode)
        when {
            !state.value.running && !inFlight -> Unit
            name == null -> reset()
            name != profile -> {
                profile = name
                request(userAction = true)
            }
        }
    }

    override fun nextStop() {
        val s = session ?: return
        stops.firstOrNull()?.let { skipped = skipped + it.position }
        stops = stops.drop(1)
        if (stops.isEmpty()) {
            reset()
        } else {
            s.engine.advanceLeg()
            lastFrame = lastFix?.let { s.engine.update(it, 0.0) }
            publish()
        }
    }

    override fun stopGuidance() = reset()

    override fun setVoice(on: Boolean) {
        speaker.setOn(on)
        state.value = state.value.copy(voice = voiceStatus())
    }

    override fun setAlarmRinging(ringing: Boolean) = speaker.setRinging(ringing)

    private fun endsWith(routeStops: List<GuidanceStop>, remaining: List<GuidanceStop>): Boolean =
        remaining.size <= routeStops.size && routeStops.takeLast(remaining.size).map { it.position } == remaining.map { it.position }

    private fun voiceStatus(): VoiceStatus = when {
        !speaker.on -> VoiceStatus.MUTED
        speaker.unavailable -> VoiceStatus.UNAVAILABLE
        else -> VoiceStatus.ON
    }

    private fun reset() {
        job?.cancel()
        job = null
        generation++
        inFlight = false
        speaker.silence()
        session = null
        lastFrame = null
        offStreak = 0
        notice = null
        skipped = emptySet()
        state.value = GuidanceState(voice = voiceStatus())
    }

    private fun crash() {
        job?.cancel()
        generation++
        inFlight = false
        speaker.silence()
        session = null
        state.value = GuidanceState(phase = GuidancePhase.FAILED, notice = GuidanceText.STOPPED, voice = voiceStatus(), canRestart = true)
    }

    /** Asks the gateway for a route from the last fix through the stops still to visit. */
    private fun request(userAction: Boolean) {
        val from = lastFix
        val to = stops
        val allowed = if (userAction) gate.mayStart() else gate.mayReroute()
        when {
            inFlight || from == null || to.isEmpty() -> Unit
            !allowed -> degrade(Failure.PAUSED)
            else -> {
                gate.noteRequest()
                inFlight = true
                val mine = ++generation
                if (session == null) state.value = GuidanceState(phase = GuidancePhase.STARTING, voice = voiceStatus())
                job = scope.launch {
                    val answer = try {
                        port.guide(from, to.map { it.position }, profile)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (ignored: Exception) {
                        GuidanceAnswer.Failed
                    }
                    if (mine == generation) answered(answer, to)
                }
            }
        }
    }

    private fun answered(answer: GuidanceAnswer, asked: List<GuidanceStop>) {
        inFlight = false
        try {
            when (answer) {
                is GuidanceAnswer.Ok -> adopt(answer.route, asked)
                is GuidanceAnswer.Busy -> {
                    gate.noteBusy(answer.retryAfterS)
                    degrade(Failure.PAUSED)
                }
                GuidanceAnswer.Offline -> degrade(Failure.OFFLINE)
                GuidanceAnswer.NoRoute -> degrade(Failure.NO_ROAD)
                GuidanceAnswer.Failed -> degrade(Failure.PAUSED)
            }
        } catch (ignored: Exception) {
            crash()
        }
    }

    private fun adopt(route: GuidanceRoute, asked: List<GuidanceStop>) {
        if (!route.usable) {
            degrade(Failure.PAUSED)
            return
        }
        val s = GuidanceSession(route, asked)
        session = s
        notice = null
        offStreak = 0
        lastFrame = lastFix?.let { s.engine.update(it, 0.0) }
        // Stops were edited while this route was on its way: ask again for the current ones.
        if (!endsWith(asked, stops)) request(userAction = true) else s.engine.alignLeg(asked.size - stops.size)
        lastFrame?.let { s.due(it).forEach(speaker::say) }
        publish()
    }

    private enum class Failure { PAUSED, OFFLINE, NO_ROAD }

    /** The answer was not a route: before one, guidance did not start; after one, the last route stays and a notice says why. */
    private fun degrade(why: Failure) {
        val label = stops.firstOrNull()?.label.orEmpty()
        val s = session
        if (s == null) {
            val text = when (why) {
                Failure.OFFLINE -> GuidanceText.OFFLINE_START
                Failure.NO_ROAD -> GuidanceText.noRoad(label)
                Failure.PAUSED -> GuidanceText.PAUSED_START
            }
            state.value = GuidanceState(phase = GuidancePhase.FAILED, notice = text, voice = voiceStatus())
        } else {
            notice = when (why) {
                Failure.OFFLINE -> GuidanceText.OFFLINE_DRIVING
                Failure.NO_ROAD -> GuidanceText.noRoad(label)
                Failure.PAUSED -> GuidanceText.reroutePaused(label.ifEmpty { null }, straightLineM())
            }
            publish()
        }
    }

    private fun straightLineM(): Double? {
        val here = lastFix
        val next = stops.firstOrNull()
        return if (here != null && next != null) Geo.distanceMeters(here, next.position) else null
    }

    private fun publish() {
        val s = session ?: return
        val frame = lastFrame ?: s.engine.initial()
        state.value = GuidanceState(
            phase = if (frame.arrived) GuidancePhase.ARRIVED else GuidancePhase.GUIDING,
            banner = s.banner(frame),
            notice = notice,
            voice = voiceStatus(),
            line = s.engine.path,
            position = frame.snapped,
            headingDeg = frame.headingDeg.toFloat(),
            attribution = s.engine.route.attribution.ifEmpty { null },
            attributionUrl = s.engine.route.attributionUrl,
            fixTheMapUrl = s.engine.route.fixTheMapUrl,
        )
    }

    private companion object {
        /** Off the route on this many fixes in a row is a confirmed signal. */
        const val CONFIRM_FIXES = 2
    }
}
