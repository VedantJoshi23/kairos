package io.github.vedantjoshi23.kairos.feature.places.platform

import io.github.vedantjoshi23.kairos.core.config.GatewayResponse
import io.github.vedantjoshi23.kairos.core.config.GatewayTransport
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.places.api.Place
import io.github.vedantjoshi23.kairos.feature.places.api.SearchBoost
import io.github.vedantjoshi23.kairos.feature.places.domain.FoundPlaces
import io.github.vedantjoshi23.kairos.feature.places.domain.PlacesAnswer
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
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

    @Test fun aBoostedSearchNamesTheModeAndSplitsPrimaryFromExtras() = runBlocking<Unit> {
        // FEAT-PROVIDER-GATEWAY v1.2.1 §3: the first primaryCount results are the unboosted query.
        val answer = """{"results":[{"name":"Andheri","lat":19.1197,"lon":72.8464,"osmKey":"place","osmValue":"suburb"},
            {"name":"Andheri","lat":19.1197,"lon":72.8464,"osmKey":"railway","osmValue":"station"}],
            "primaryCount":1,"boostApplied":true,"attribution":"Search by Photon","attributionUrl":"u"}"""
        var sent = ""
        val places = GatewayPlaces({ _, json ->
            sent = json
            GatewayResponse.Ok(answer)
        })
        val found = places.searchBoosted("andheri", null, 8, SearchBoost.RAIL)
        val suburb = Place("Andheri", null, LatLng(19.1197, 72.8464), "place", "suburb")
        val rail = Place("Andheri", null, LatLng(19.1197, 72.8464), "railway", "station")
        assertEquals(PlacesAnswer.Ok(FoundPlaces(listOf(suburb), listOf(rail), boosted = true), "Search by Photon"), found)
        val body = Json.parseToJsonElement(sent).jsonObject
        assertEquals(setOf("q", "limit", "lang", "boost"), body.keys)
        assertEquals("RAIL", body.getValue("boost").jsonPrimitive.content)
        // NONE sends no boost; an answer without primaryCount (an older gateway) is all primary.
        places.searchBoosted("andheri", null, 8, SearchBoost.NONE)
        assertEquals(setOf("q", "limit", "lang"), Json.parseToJsonElement(sent).jsonObject.keys)
        val old = GatewayPlaces({ _, _ -> GatewayResponse.Ok(results) }).searchBoosted("delhi", null, 8, SearchBoost.ROAD)
        assertEquals(PlacesAnswer.Ok(FoundPlaces(listOf(station), emptyList(), boosted = false), "Search by Photon"), old)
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
