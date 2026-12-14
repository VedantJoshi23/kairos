package io.github.vedantjoshi23.kairos.feature.routing.platform

import io.github.vedantjoshi23.kairos.core.config.GatewayResponse
import io.github.vedantjoshi23.kairos.core.config.GatewayTransport
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.routing.domain.RouteAnswer
import io.github.vedantjoshi23.kairos.feature.routing.domain.RoutePort
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/**
 * `POST /v1/route` on the gateway (FEAT-PROVIDER-GATEWAY §4; STD-API rule 4): the two points
 * and the profile in the body, nothing else (Law 5). The answer is mapped to [RouteAnswer].
 */
class GatewayRoutePort(private val transport: GatewayTransport) : RoutePort {
    override suspend fun route(from: LatLng, to: LatLng, profile: String): RouteAnswer {
        val body = buildJsonObject {
            putJsonObject("from") { point(from) }
            putJsonObject("to") { point(to) }
            put("profile", profile)
        }
        return when (val r = transport.post(PATH, body.toString())) {
            is GatewayResponse.Ok -> parse(r.body) ?: RouteAnswer.Failed
            is GatewayResponse.Throttled -> RouteAnswer.Busy
            is GatewayResponse.Refused -> if (r.status == NO_ROUTE) RouteAnswer.NoRoute else RouteAnswer.Failed
            is GatewayResponse.Unreachable -> if (r.timedOut) RouteAnswer.Failed else RouteAnswer.Offline
        }
    }

    companion object {
        const val PATH = "/v1/route"
        const val NO_ROUTE = 422

        /** The gateway's route answer; null if it is not one. */
        fun parse(text: String): RouteAnswer.Ok? = runCatching {
            val o = Json.parseToJsonElement(text).jsonObject
            val points = o.getValue("geometry").jsonArray.map { pair ->
                val a = pair.jsonArray
                LatLng(a[0].jsonPrimitive.double, a[1].jsonPrimitive.double)
            }
            RouteAnswer.Ok(points, o.getValue("distanceM").jsonPrimitive.double, o.getValue("durationS").jsonPrimitive.double, o.text("attribution").orEmpty(), o.text("fixTheMapUrl"))
        }.getOrNull()?.takeIf { it.points.size >= 2 }

        private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
    }
}

private fun JsonObjectBuilder.point(p: LatLng) {
    put("lat", p.lat)
    put("lon", p.lon)
}
