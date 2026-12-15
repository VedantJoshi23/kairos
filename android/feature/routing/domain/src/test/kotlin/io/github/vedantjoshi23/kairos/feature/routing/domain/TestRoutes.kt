package io.github.vedantjoshi23.kairos.feature.routing.domain

import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.routing.api.GuidanceStop
import kotlin.math.cos

/**
 * An L-shaped two-leg route near Mumbai, in metres east and north of its start: leg 0 goes east
 * 400 m then north 150 m to Grocer A; leg 1 goes north 300 m more to Grocer B.
 */
internal object TestRoutes {
    private const val M_PER_DEG = 111_194.93

    fun p(eastM: Double, northM: Double): LatLng = LatLng(19.0 + northM / M_PER_DEG, 72.8 + eastM / (M_PER_DEG * cos(Math.toRadians(19.0))))

    val stopA = GuidanceStop(p(400.0, 150.0), "Grocer A")
    val stopB = GuidanceStop(p(400.0, 450.0), "Grocer B")
    val stops = listOf(stopA, stopB)

    private fun maneuver(type: String, modifier: String?, text: String) = StepManeuver(type, modifier, text)

    val steps = listOf(
        GuidanceStep(
            0,
            "Marine Drive",
            maneuver("depart", null, "Head east on Marine Drive"),
            listOf(p(0.0, 0.0), p(400.0, 0.0)),
            listOf(VoicePrompt(400.0, "Head east on Marine Drive"), VoicePrompt(100.0, "In 100 meters, turn left onto Park Road")),
            listOf(BannerPrompt(400.0, "Turn left onto Park Road", "Park Road", "turn", "left")),
        ),
        GuidanceStep(
            0,
            "Park Road",
            maneuver("turn", "left", "Turn left onto Park Road"),
            listOf(p(400.0, 0.0), p(400.0, 150.0)),
            listOf(VoicePrompt(100.0, "In 100 meters, you will arrive")),
            listOf(BannerPrompt(150.0, "Arrive at your destination", null, "arrive", null)),
        ),
        GuidanceStep(0, "Park Road", maneuver("arrive", null, "You have arrived at your destination"), listOf(p(400.0, 150.0)), emptyList(), emptyList()),
        GuidanceStep(
            1,
            "Park Road",
            maneuver("depart", null, "Head north on Park Road"),
            listOf(p(400.0, 150.0), p(400.0, 450.0)),
            listOf(VoicePrompt(300.0, "Head north on Park Road"), VoicePrompt(50.0, "In 50 meters, you will arrive")),
            listOf(BannerPrompt(300.0, "Arrive at your destination", null, "arrive", null)),
        ),
        GuidanceStep(1, "Park Road", maneuver("arrive", null, "You have arrived at your destination"), listOf(p(400.0, 450.0)), emptyList(), emptyList()),
    )

    val route = GuidanceRoute(steps, "Routing by FOSSGIS", "https://www.openstreetmap.org/copyright", "https://www.openstreetmap.org/fixthemap")
}

internal class FakeVoice : GuidanceVoice {
    var present = true
    var failOnSpeak = false
    val spoken = mutableListOf<String>()
    var stops = 0
    override val available: Boolean get() = present

    override fun speak(text: String) {
        check(!failOnSpeak) { "voice failed" }
        spoken += text
    }

    override fun stop() {
        stops++
    }
}
