package io.github.vedantjoshi23.kairos.feature.routing.platform

import io.github.vedantjoshi23.kairos.core.config.GatewayResponse
import io.github.vedantjoshi23.kairos.core.config.GatewayTransport
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.routing.domain.RouteAnswer
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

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
}
