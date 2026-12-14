package io.github.vedantjoshi23.kairos.feature.places.platform

import io.github.vedantjoshi23.kairos.core.config.GatewayResponse
import io.github.vedantjoshi23.kairos.core.config.GatewayTransport
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.places.api.Place
import io.github.vedantjoshi23.kairos.feature.places.api.SearchBoost
import io.github.vedantjoshi23.kairos.feature.places.domain.FoundPlaces
import io.github.vedantjoshi23.kairos.feature.places.domain.PlacesAnswer
import io.github.vedantjoshi23.kairos.feature.places.domain.PlacesPort
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.double
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/**
 * `POST /v1/search` and `POST /v1/reverse` on the gateway (FEAT-PROVIDER-GATEWAY §4; STD-API
 * rule 4): the query, the coarsened bias and the mode's boost (a category) in the body, nothing
 * else (Law 5).
 */
class GatewayPlaces(private val transport: GatewayTransport, private val lang: String = "en") : PlacesPort {
    override suspend fun search(query: String, bias: LatLng?, limit: Int): PlacesAnswer<List<Place>> =
        when (val a = searchBoosted(query, bias, limit, SearchBoost.NONE)) {
            is PlacesAnswer.Ok -> PlacesAnswer.Ok(a.value.primary, a.attribution)
            PlacesAnswer.Offline -> PlacesAnswer.Offline
            PlacesAnswer.Unavailable -> PlacesAnswer.Unavailable
        }

    /**
     * With a [boost] other than NONE, the body names it (FEAT-PROVIDER-GATEWAY v1.2.1 §3); the
     * answer's first `primaryCount` results are the unboosted query, the rest the boost query's
     * extras, and `boostApplied` says whether the gateway ran it.
     */
    override suspend fun searchBoosted(query: String, bias: LatLng?, limit: Int, boost: SearchBoost): PlacesAnswer<FoundPlaces> {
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
            if (boost != SearchBoost.NONE) put("boost", boost.name)
        }
        return answer(transport.post(SEARCH, body.toString())) { o ->
            val all = o.getValue("results").jsonArray
            val primaryCount = (o["primaryCount"] as? JsonPrimitive)?.intOrNull?.coerceIn(0, all.size) ?: all.size
            val boosted = (o["boostApplied"] as? JsonPrimitive)?.booleanOrNull == true
            FoundPlaces(all.take(primaryCount).mapNotNull(::place), all.drop(primaryCount).mapNotNull(::place), boosted)
        }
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
