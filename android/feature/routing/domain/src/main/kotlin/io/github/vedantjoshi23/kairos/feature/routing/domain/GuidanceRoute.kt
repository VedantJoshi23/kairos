package io.github.vedantjoshi23.kairos.feature.routing.domain

import io.github.vedantjoshi23.kairos.core.kernel.LatLng

/** A spoken prompt: say [text] once fewer than [atM] metres remain on its step. */
data class VoicePrompt(val atM: Double, val text: String)

/** Banner text to show once fewer than [atM] metres remain on its step; [type] and [modifier] pick the arrow. */
data class BannerPrompt(val atM: Double, val primary: String, val secondary: String?, val type: String?, val modifier: String?)

/** The maneuver that starts a step, in the answer's own words ("turn", "sharp left", "Turn left onto Main Street"). */
data class StepManeuver(val type: String, val modifier: String?, val instruction: String)

/**
 * One step of a leg. [voice] and [banners] describe the maneuver that ENDS this step (the next
 * step's [maneuver]), by metres still to go on it, as the gateway's answer defines them.
 */
data class GuidanceStep(
    val leg: Int,
    val name: String,
    val maneuver: StepManeuver,
    val points: List<LatLng>,
    val voice: List<VoicePrompt>,
    val banners: List<BannerPrompt>,
)

/**
 * The gateway's guidance route (`POST /v1/route/guidance`): one leg per stop, in order, each a
 * list of steps with geometry, banner text and voice text. [attribution] and [fixTheMapUrl] are
 * shown while it is followed (R11).
 */
data class GuidanceRoute(val steps: List<GuidanceStep>, val attribution: String, val attributionUrl: String?, val fixTheMapUrl: String?) {
    val legCount: Int get() = (steps.maxOfOrNull { it.leg } ?: -1) + 1

    /** A route with no steps, or fewer than two points in all, cannot be followed. */
    val usable: Boolean get() = steps.isNotEmpty() && steps.sumOf { it.points.size } >= 2
}

/** What the gateway answered to a guidance request. */
sealed interface GuidanceAnswer {
    data class Ok(val route: GuidanceRoute) : GuidanceAnswer

    /** 429 or 503. [retryAfterS] is the gateway's Retry-After, if it sent one. */
    data class Busy(val retryAfterS: Long?) : GuidanceAnswer

    /** No network. */
    data object Offline : GuidanceAnswer

    /** 422: no road route to the stops. */
    data object NoRoute : GuidanceAnswer

    /** A timeout, a refusal or an unreadable answer. */
    data object Failed : GuidanceAnswer
}

/** BC7's way out to BC10 for guidance, over HTTP only (ARCH-SYSTEM §4). [profile] is foot, bike or car. */
fun interface GuidancePort {
    suspend fun guide(origin: LatLng, stops: List<LatLng>, profile: String): GuidanceAnswer
}

/** The phone's speaker for guidance (on-device text to speech). [available] is false once the phone is known to lack English voice data. */
interface GuidanceVoice {
    val available: Boolean

    fun speak(text: String)

    /** Silence now, and drop anything queued. */
    fun stop()
}
