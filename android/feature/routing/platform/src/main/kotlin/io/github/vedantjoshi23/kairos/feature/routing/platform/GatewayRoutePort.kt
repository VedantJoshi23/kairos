package io.github.vedantjoshi23.kairos.feature.routing.platform

import io.github.vedantjoshi23.kairos.core.config.GatewayResponse
import io.github.vedantjoshi23.kairos.core.config.GatewayTransport
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.routing.api.RouteLeg
import io.github.vedantjoshi23.kairos.feature.routing.domain.MultiRouteAnswer
import io.github.vedantjoshi23.kairos.feature.routing.domain.MultiRoutePort
import io.github.vedantjoshi23.kairos.feature.routing.domain.RouteAnswer
import io.github.vedantjoshi23.kairos.feature.routing.domain.RoutePort
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * `POST /v1/route` and, from slice R1, `POST /v1/route/multi` on the gateway
 * (FEAT-PROVIDER-GATEWAY §4; STD-API rule 4): points and the profile in the body, nothing else
 * (Law 5; DOM-ROUTING Invariant 5). Answers are mapped to [RouteAnswer] and [MultiRouteAnswer].
 * The transport runs off the main thread and never throws.
 */
class GatewayRoutePort(private val transport: GatewayTransport) :
    RoutePort,
    MultiRoutePort {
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

    override suspend fun multi(origin: LatLng?, stops: List<LatLng>, profile: String, optimise: Boolean, fixedLast: Boolean): MultiRouteAnswer {
        val body = buildJsonObject {
            origin?.let { o -> putJsonObject("origin") { point(o) } }
            putJsonArray("stops") { stops.forEach { s -> addJsonObject { point(s) } } }
            put("profile", profile)
            put("optimise", optimise)
            put("fixedLast", fixedLast)
        }
        return when (val r = transport.post(MULTI_PATH, body.toString())) {
            is GatewayResponse.Ok -> parseMulti(r.body) ?: MultiRouteAnswer.Failed
            is GatewayResponse.Throttled -> MultiRouteAnswer.Busy(r.retryAfterS)
            is GatewayResponse.Refused -> MultiRouteAnswer.Failed
            is GatewayResponse.Unreachable -> if (r.timedOut) MultiRouteAnswer.Failed else MultiRouteAnswer.Offline
        }
    }

    companion object {
        const val PATH = "/v1/route"
        const val MULTI_PATH = "/v1/route/multi"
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

        /** The gateway's multi-stop answer; null if it is not one. */
        fun parseMulti(text: String): MultiRouteAnswer.Ok? = runCatching {
            val o = Json.parseToJsonElement(text).jsonObject
            val order = (o["order"] as? JsonArray)?.map { it.jsonPrimitive.int }
            val legs = o.getValue("legs").jsonArray.map { leg ->
                val l = leg.jsonObject
                RouteLeg(l.getValue("distanceM").jsonPrimitive.double, l.getValue("durationS").jsonPrimitive.double)
            }
            MultiRouteAnswer.Ok(order, legs, latLngs(o.getValue("geometry").jsonArray), o.text("attribution").orEmpty())
        }.getOrNull()?.takeIf { it.line.size >= 2 && it.legs.isNotEmpty() }

        private fun latLngs(a: JsonArray): List<LatLng> = a.map { pair ->
            val p = pair.jsonArray
            LatLng(p[0].jsonPrimitive.double, p[1].jsonPrimitive.double)
        }

        private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
    }
}

private fun JsonObjectBuilder.point(p: LatLng) {
    put("lat", p.lat)
    put("lon", p.lon)
}
