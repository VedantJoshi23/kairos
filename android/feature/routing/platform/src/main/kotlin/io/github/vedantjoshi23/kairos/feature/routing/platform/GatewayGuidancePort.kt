package io.github.vedantjoshi23.kairos.feature.routing.platform

import io.github.vedantjoshi23.kairos.core.config.GatewayResponse
import io.github.vedantjoshi23.kairos.core.config.GatewayTransport
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.routing.domain.BannerPrompt
import io.github.vedantjoshi23.kairos.feature.routing.domain.GuidanceAnswer
import io.github.vedantjoshi23.kairos.feature.routing.domain.GuidancePort
import io.github.vedantjoshi23.kairos.feature.routing.domain.GuidanceRoute
import io.github.vedantjoshi23.kairos.feature.routing.domain.GuidanceStep
import io.github.vedantjoshi23.kairos.feature.routing.domain.Polyline6
import io.github.vedantjoshi23.kairos.feature.routing.domain.StepManeuver
import io.github.vedantjoshi23.kairos.feature.routing.domain.VoicePrompt
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * `POST /v1/route/guidance` (FEAT-PROVIDER-GATEWAY v1.2.1 §3; ADR-0013 point 5): the origin,
 * the stops in order and the profile in the body, and nothing else, no labels and no trip id
 * (STD-API rule 4; Law 5). The answer's `route` is one directions route (Mapbox Directions v5
 * names, polyline6 geometry, [lon, lat] positions); it is read here into [GuidanceRoute]
 * without navigation-core (DIV-019: that SDK needs Kotlin 2.4). The transport runs off the main
 * thread and never throws.
 */
class GatewayGuidancePort(private val transport: GatewayTransport) : GuidancePort {
    override suspend fun guide(origin: LatLng, stops: List<LatLng>, profile: String): GuidanceAnswer {
        val body = buildJsonObject {
            putJsonObject("origin") { point(origin) }
            putJsonArray("stops") { stops.forEach { s -> addJsonObject { point(s) } } }
            put("profile", profile)
        }
        return when (val r = transport.post(PATH, body.toString())) {
            is GatewayResponse.Ok -> parse(r.body)?.let { GuidanceAnswer.Ok(it) } ?: GuidanceAnswer.Failed
            is GatewayResponse.Throttled -> GuidanceAnswer.Busy(r.retryAfterS)
            is GatewayResponse.Refused -> if (r.status == NO_ROUTE) GuidanceAnswer.NoRoute else GuidanceAnswer.Failed
            is GatewayResponse.Unreachable -> if (r.timedOut) GuidanceAnswer.Failed else GuidanceAnswer.Offline
        }
    }

    companion object {
        const val PATH = "/v1/route/guidance"
        const val NO_ROUTE = 422

        /** The gateway's guidance answer; null if it is not a usable one. */
        fun parse(text: String): GuidanceRoute? = runCatching {
            val o = Json.parseToJsonElement(text).jsonObject
            val steps = ArrayList<GuidanceStep>()
            o.getValue("route").jsonObject.getValue("legs").jsonArray.forEachIndexed { leg, l ->
                l.jsonObject.getValue("steps").jsonArray.forEach { steps += step(leg, it.jsonObject) }
            }
            GuidanceRoute(steps, o.text("attribution").orEmpty(), o.text("attributionUrl"), o.text("fixTheMapUrl"))
        }.getOrNull()?.takeIf { it.usable }

        private fun step(leg: Int, s: JsonObject): GuidanceStep {
            val m = s.getValue("maneuver").jsonObject
            return GuidanceStep(
                leg = leg,
                name = s.text("name").orEmpty(),
                maneuver = StepManeuver(m.text("type").orEmpty(), m.text("modifier"), m.text("instruction").orEmpty()),
                points = Polyline6.decode(s.text("geometry").orEmpty()),
                voice = s.list("voiceInstructions").map { VoicePrompt(it.getValue("distanceAlongGeometry").jsonPrimitive.double, it.text("announcement").orEmpty()) },
                banners = s.list("bannerInstructions").map { banner(it) },
            )
        }

        private fun banner(b: JsonObject): BannerPrompt {
            val primary = b.getValue("primary").jsonObject
            return BannerPrompt(
                atM = b.getValue("distanceAlongGeometry").jsonPrimitive.double,
                primary = primary.text("text").orEmpty(),
                secondary = (b["secondary"] as? JsonObject)?.text("text"),
                type = primary.text("type"),
                modifier = primary.text("modifier"),
            )
        }

        private fun JsonObject.list(key: String): List<JsonObject> = (this[key] as? JsonArray)?.map { it.jsonObject }.orEmpty()

        private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
    }
}

private fun JsonObjectBuilder.point(p: LatLng) {
    put("lat", p.lat)
    put("lon", p.lon)
}
