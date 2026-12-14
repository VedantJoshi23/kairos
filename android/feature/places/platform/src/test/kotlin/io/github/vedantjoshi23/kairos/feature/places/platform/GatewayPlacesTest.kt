package io.github.vedantjoshi23.kairos.feature.places.platform

import io.github.vedantjoshi23.kairos.core.config.GatewayResponse
import io.github.vedantjoshi23.kairos.core.config.GatewayTransport
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.places.api.Place
import io.github.vedantjoshi23.kairos.feature.places.domain.PlacesAnswer
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

class GatewayPlacesTest {
    private val results = """{"results":[{"name":"New Delhi","detail":"Delhi, India","lat":28.6328,"lon":77.2195,"osmKey":"railway","osmValue":"station"},
        {"detail":"no name"}],"attribution":"Search by Photon","attributionUrl":"https://www.openstreetmap.org/copyright"}"""
    private val station = Place("New Delhi", "Delhi, India", LatLng(28.6328, 77.2195), "railway", "station")

    @Test fun searchPostsTheQueryAndBiasOnly() = runBlocking<Unit> {
        var sent: Pair<String, String>? = null
        val places = GatewayPlaces({ path, json ->
            sent = path to json
            GatewayResponse.Ok(results)
        })
        assertEquals(PlacesAnswer.Ok(listOf(station), "Search by Photon"), places.search("delhi", LatLng(28.61, 77.21), 8))
        val (path, json) = sent!!
        assertEquals("/v1/search", path)
        val body = Json.parseToJsonElement(json).jsonObject
        assertEquals(setOf("q", "bias", "limit", "lang"), body.keys)
        places.search("delhi", null, 8)
        assertEquals(setOf("q", "limit", "lang"), Json.parseToJsonElement(sent!!.second).jsonObject.keys)
    }

    @Test fun reverseReadsOnePlaceOrNone() = runBlocking<Unit> {
        val one = GatewayPlaces({ _, _ -> GatewayResponse.Ok("""{"place":{"name":"Janpath","lat":28.6,"lon":77.2},"attribution":"Nominatim"}""") })
        assertEquals(PlacesAnswer.Ok(Place("Janpath", null, LatLng(28.6, 77.2)), "Nominatim"), one.reverse(LatLng(28.6, 77.2)))
        val none = GatewayPlaces({ _, _ -> GatewayResponse.Ok("""{"place":null,"attribution":"Photon"}""") })
        assertEquals(PlacesAnswer.Ok(null, "Photon"), none.reverse(LatLng(28.6, 77.2)))
    }

    @Test fun failuresMapToOfflineOrUnavailable() = runBlocking<Unit> {
        fun places(r: GatewayResponse) = GatewayPlaces(GatewayTransport { _, _ -> r })
        assertEquals(PlacesAnswer.Offline, places(GatewayResponse.Unreachable(timedOut = false)).search("cafe", null, 8))
        assertEquals(PlacesAnswer.Unavailable, places(GatewayResponse.Unreachable(timedOut = true)).search("cafe", null, 8))
        assertEquals(PlacesAnswer.Unavailable, places(GatewayResponse.Throttled(5)).search("cafe", null, 8))
        assertEquals(PlacesAnswer.Unavailable, places(GatewayResponse.Refused(400)).search("cafe", null, 8))
        assertEquals(PlacesAnswer.Unavailable, places(GatewayResponse.Ok("[]")).search("cafe", null, 8))
    }
}
