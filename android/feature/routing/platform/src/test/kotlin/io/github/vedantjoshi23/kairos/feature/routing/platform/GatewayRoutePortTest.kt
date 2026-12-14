package io.github.vedantjoshi23.kairos.feature.routing.platform

import io.github.vedantjoshi23.kairos.core.config.GatewayResponse
import io.github.vedantjoshi23.kairos.core.config.GatewayTransport
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.routing.api.RouteLeg
import io.github.vedantjoshi23.kairos.feature.routing.domain.MultiRouteAnswer
import io.github.vedantjoshi23.kairos.feature.routing.domain.RouteAnswer
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class GatewayRoutePortTest {
    private val from = LatLng(28.6139, 77.209)
    private val to = LatLng(28.6328, 77.2195)
    private val answer = """{"profile":"foot","distanceM":2400.5,"durationS":610.0,"geometry":[[28.6139,77.209],[28.6328,77.2195]],
        "attribution":"Route by OSRM","attributionUrl":"https://www.openstreetmap.org/copyright","fixTheMapUrl":"https://www.openstreetmap.org/fixthemap"}"""

    @Test fun postsOnlyThePointsAndTheProfile() = runBlocking<Unit> {
        var sent: Pair<String, String>? = null
        val port = GatewayRoutePort { path, json ->
            sent = path to json
            GatewayResponse.Ok(answer)
        }
        val ok = assertIs<RouteAnswer.Ok>(port.route(from, to, "foot"))
        assertEquals(listOf(from, to), ok.points)
        assertEquals(2400.5, ok.distanceM)
        assertEquals("https://www.openstreetmap.org/fixthemap", ok.fixTheMapUrl)
        val (path, json) = sent!!
        assertEquals("/v1/route", path)
        val body = Json.parseToJsonElement(json).jsonObject
        assertEquals(setOf("from", "to", "profile"), body.keys)
        assertEquals(setOf("lat", "lon"), body.getValue("from").jsonObject.keys)
    }

    @Test fun responsesMapToAnswers() = runBlocking<Unit> {
        fun port(r: GatewayResponse) = GatewayRoutePort(GatewayTransport { _, _ -> r })
        assertEquals(RouteAnswer.Busy, port(GatewayResponse.Throttled(5)).route(from, to, "car"))
        assertEquals(RouteAnswer.NoRoute, port(GatewayResponse.Refused(422)).route(from, to, "car"))
        assertEquals(RouteAnswer.Failed, port(GatewayResponse.Refused(400)).route(from, to, "car"))
        assertEquals(RouteAnswer.Offline, port(GatewayResponse.Unreachable(timedOut = false)).route(from, to, "car"))
        assertEquals(RouteAnswer.Failed, port(GatewayResponse.Unreachable(timedOut = true)).route(from, to, "car"))
        assertEquals(RouteAnswer.Failed, port(GatewayResponse.Ok("<html>")).route(from, to, "car"))
        assertEquals(RouteAnswer.Failed, port(GatewayResponse.Ok("""{"distanceM":1,"durationS":1,"geometry":[[1,2]]}""")).route(from, to, "car"))
    }

    private val multiAnswer = """{"profile":"foot","order":[1,0],"legs":[{"distanceM":1200.0,"durationS":900.0},{"distanceM":800.0,"durationS":600.0}],
        "distanceM":2000.0,"durationS":1500.0,"geometry":[[28.6139,77.209],[28.62,77.21],[28.6328,77.2195]],
        "attribution":"Route by OSRM","attributionUrl":"https://www.openstreetmap.org/copyright","fixTheMapUrl":"https://www.openstreetmap.org/fixthemap"}"""

    @Test fun multiPostsOnlyPointsModeAndFlags() = runBlocking<Unit> {
        var sent: Pair<String, String>? = null
        val port = GatewayRoutePort { path, json ->
            sent = path to json
            GatewayResponse.Ok(multiAnswer)
        }
        val ok = assertIs<MultiRouteAnswer.Ok>(port.multi(from, listOf(to, from), "foot", optimise = true, fixedLast = false))
        assertEquals(listOf(1, 0), ok.order)
        assertEquals(listOf(RouteLeg(1200.0, 900.0), RouteLeg(800.0, 600.0)), ok.legs)
        assertEquals(3, ok.line.size)
        assertEquals("Route by OSRM", ok.attribution)
        val (path, json) = sent!!
        assertEquals("/v1/route/multi", path)
        val body = Json.parseToJsonElement(json).jsonObject
        assertEquals(setOf("origin", "stops", "profile", "optimise", "fixedLast"), body.keys)
        assertEquals(2, body.getValue("stops").jsonArray.size)
        assertEquals(setOf("lat", "lon"), body.getValue("stops").jsonArray[0].jsonObject.keys)
        // With no fix, no origin is sent at all.
        port.multi(null, listOf(to, from), "car", optimise = false, fixedLast = false)
        assertEquals(setOf("stops", "profile", "optimise", "fixedLast"), Json.parseToJsonElement(sent!!.second).jsonObject.keys)
    }

    @Test fun multiResponsesMapToAnswers() = runBlocking<Unit> {
        suspend fun answer(r: GatewayResponse) = GatewayRoutePort(GatewayTransport { _, _ -> r }).multi(from, listOf(to), "walk", optimise = false, fixedLast = false)
        assertEquals(MultiRouteAnswer.Busy(7), answer(GatewayResponse.Throttled(7)))
        assertEquals(MultiRouteAnswer.Failed, answer(GatewayResponse.Refused(400)))
        assertEquals(MultiRouteAnswer.Offline, answer(GatewayResponse.Unreachable(timedOut = false)))
        assertEquals(MultiRouteAnswer.Failed, answer(GatewayResponse.Unreachable(timedOut = true)))
        assertEquals(MultiRouteAnswer.Failed, answer(GatewayResponse.Ok("<html>")))
        assertEquals(MultiRouteAnswer.Failed, answer(GatewayResponse.Ok("""{"legs":[],"geometry":[[1,2],[3,4]]}""")))
        assertNull(assertIs<MultiRouteAnswer.Ok>(answer(GatewayResponse.Ok(multiAnswer.replace("\"order\":[1,0]", "\"order\":null")))).order)
    }
}
