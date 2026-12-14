package io.github.vedantjoshi23.kairos.feature.places.platform

import io.github.vedantjoshi23.kairos.core.config.GatewayResponse
import io.github.vedantjoshi23.kairos.core.config.GatewayTransport
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.places.api.Place
import io.github.vedantjoshi23.kairos.feature.places.domain.PlacesAnswer
import io.github.vedantjoshi23.kairos.feature.places.domain.PlacesPort
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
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
 * `POST /v1/search` and `POST /v1/reverse` on the gateway (FEAT-PROVIDER-GATEWAY §4; STD-API
 * rule 4): the query and the coarsened bias in the body, nothing else (Law 5).
 */
class GatewayPlaces(private val transport: GatewayTransport, private val lang: String = "en") : PlacesPort {
    override suspend fun search(query: String, bias: LatLng?, limit: Int): PlacesAnswer<List<Place>> {
        val body = buildJsonObject {
            put("q", query)
            bias?.let { b ->
                putJsonObject("bias") {
                    put("lat", b.lat)
                    put("lon", b.lon)
                }
            }
            put("limit", limit)
            put("lang", lang)
        }
        return answer(transport.post(SEARCH, body.toString())) { o -> o.getValue("results").jsonArray.mapNotNull(::place) }
    }

    override suspend fun reverse(at: LatLng): PlacesAnswer<Place?> {
        val body = buildJsonObject {
            putJsonObject("point") {
                put("lat", at.lat)
                put("lon", at.lon)
            }
        }
        return answer(transport.post(REVERSE, body.toString())) { o -> o["place"]?.let(::place) }
    }

    companion object {
        const val SEARCH = "/v1/search"
        const val REVERSE = "/v1/reverse"

        private fun <T> answer(r: GatewayResponse, read: (JsonObject) -> T): PlacesAnswer<T> = when (r) {
            is GatewayResponse.Ok -> runCatching {
                val o = Json.parseToJsonElement(r.body).jsonObject
                PlacesAnswer.Ok(read(o), o.text("attribution"))
            }.getOrDefault(PlacesAnswer.Unavailable)
            is GatewayResponse.Unreachable -> if (r.timedOut) PlacesAnswer.Unavailable else PlacesAnswer.Offline
            is GatewayResponse.Throttled, is GatewayResponse.Refused -> PlacesAnswer.Unavailable
        }

        /** One result; null if it is not a place (a JSON null included). */
        fun place(e: JsonElement): Place? = runCatching {
            val o = e.jsonObject
            val name = o.text("name") ?: return null
            Place(name, o.text("detail"), LatLng(o.getValue("lat").jsonPrimitive.double, o.getValue("lon").jsonPrimitive.double), o.text("osmKey"), o.text("osmValue"))
        }.getOrNull()

        private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
    }
}
