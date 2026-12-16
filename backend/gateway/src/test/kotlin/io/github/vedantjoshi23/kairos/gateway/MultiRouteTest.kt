package io.github.vedantjoshi23.kairos.gateway

import io.ktor.client.engine.mock.respond
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.decodeFromString
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * `POST /v1/route/multi` (ADR-0012 point 1; FEAT-PROVIDER-GATEWAY v1.1.0 §3), end to end
 * through the Ktor module with the provider mocked: OSRM `trip` for the order, `route` for the
 * legs and line, the per-client cap of 6 a minute, coarsened cache keys, and strict bodies.
 */
class MultiRouteTest {
    private fun run(providers: Providers4Test, config: GatewayConfig = testConfig(), block: suspend ApplicationTestBuilder.(Gateway) -> Unit) = testApplication {
        val gateway = Gateway(config, providers.engine)
        application { gatewayModule(gateway) }
        block(gateway)
    }

    private suspend fun ApplicationTestBuilder.postJson(body: String, path: String = "/v1/route/multi", client: String = "203.0.113.7"): HttpResponse =
        this.client.post(path) {
            contentType(ContentType.Application.Json)
            header(HttpHeaders.XForwardedFor, client)
            setBody(body)
        }

    /** Mumbai: You at Colaba, then three stops. */
    private val origin = """{"lat":18.92201234,"lon":72.82581234}"""
    private val stops = """[{"lat":18.9398,"lon":72.8347},{"lat":18.9322,"lon":72.8311},{"lat":18.93,"lon":72.82}]"""

    private fun body(optimise: Boolean, fixedLast: Boolean = false, origin: String? = this.origin, profile: String = "foot") =
        """{${origin?.let { "\"origin\":$it," } ?: ""}"stops":$stops,"profile":"$profile","optimise":$optimise,"fixedLast":$fixedLast}"""

    private val osrm = Providers4Test { req -> if (req.url.encodedPath.contains("/trip/")) json(OSRM_TRIP) else json(OSRM_MULTI) }

    @Test fun optimisedAsksTripForTheOrderThenRoutesThroughTheStopsInThatOrder() = run(osrm) {
        val r = postJson(body(optimise = true))
        assertEquals(HttpStatusCode.OK, r.status)
        val answer = GatewayJson.decodeFromString<MultiRouteResponse>(r.bodyAsText())
        assertEquals(listOf(2, 0, 1), answer.order)
        assertEquals(3, answer.legs.size)
        assertEquals(LegDto(1000.0, 800.0), answer.legs.first())
        assertEquals(listOf(18.922, 72.8258), answer.geometry.first())
        assertEquals(Attribution.OSRM, answer.attribution)
        assertEquals(Attribution.FIX_THE_MAP, answer.fixTheMapUrl)
        val (trip, route) = osrm.requests.map { it.url }
        // Coarsened to 4 decimals, lon,lat order, the origin first; an open path from the first point.
        assertEquals("/routed-foot/trip/v1/driving/72.8258,18.922;72.8347,18.9398;72.8311,18.9322;72.82,18.93", trip.encodedPath)
        assertEquals("first", trip.parameters["source"])
        assertEquals("false", trip.parameters["roundtrip"])
        assertEquals("any", trip.parameters["destination"])
        // The route visits stop 2, 0, 1 and never returns to the start (KC-196).
        assertEquals("/routed-foot/route/v1/driving/72.8258,18.922;72.82,18.93;72.8347,18.9398;72.8311,18.9322", route.encodedPath)
        assertEquals("false", route.parameters["steps"])
    }

    @Test fun aFixedLastStopIsAOneWayTripToTheLastPoint() = run(osrm) {
        assertEquals(HttpStatusCode.OK, postJson(body(optimise = true, fixedLast = true)).status)
        val trip = osrm.requests.first().url
        assertEquals("false", trip.parameters["roundtrip"])
        assertEquals("last", trip.parameters["destination"])
    }

    @Test fun aFixedOrderOnlyRoutesAndReturnsNoOrder() = run(osrm) {
        val r = postJson(body(optimise = false, profile = "car"))
        assertEquals(HttpStatusCode.OK, r.status)
        assertNull(GatewayJson.decodeFromString<MultiRouteResponse>(r.bodyAsText()).order)
        val sent = osrm.requests.single().url
        assertEquals("/routed-car/route/v1/driving/72.8258,18.922;72.8347,18.9398;72.8311,18.9322;72.82,18.93", sent.encodedPath)
    }

    @Test fun withNoOriginTheFirstStopStartsAndStaysFirst() {
        // Three stops, no fix: the trip runs over the stops alone, from the first.
        val trip = """{"code":"Ok","trips":[{}],"waypoints":[{"waypoint_index":0,"trips_index":0},{"waypoint_index":2,"trips_index":0},{"waypoint_index":1,"trips_index":0}]}"""
        val legs2 = OSRM_MULTI.replace(""",{"distance":3000.0,"duration":2400.0}""", "")
        val p = Providers4Test { req -> if (req.url.encodedPath.contains("/trip/")) json(trip) else json(legs2) }
        run(p) {
            val r = postJson(body(optimise = true, origin = null))
            assertEquals(HttpStatusCode.OK, r.status)
            assertEquals(listOf(0, 2, 1), GatewayJson.decodeFromString<MultiRouteResponse>(r.bodyAsText()).order)
            assertEquals("/routed-foot/route/v1/driving/72.8347,18.9398;72.82,18.93;72.8311,18.9322", p.requests[1].url.encodedPath)
        }
    }

    @Test fun oneStopFromTheOriginNeedsNoTrip() = run(Providers4Test { json(OSRM_ONE_LEG) }) {
        val p = """{"origin":$origin,"stops":[{"lat":18.9398,"lon":72.8347}],"profile":"bike","optimise":true}"""
        val r = postJson(p)
        assertEquals(HttpStatusCode.OK, r.status)
        assertEquals(listOf(0), GatewayJson.decodeFromString<MultiRouteResponse>(r.bodyAsText()).order)
    }

    @Test fun noTripsIs503AndNothingIsRouted() {
        val p = Providers4Test { json(OSRM_NO_TRIPS, HttpStatusCode.BadRequest) }
        run(p) {
            val r = postJson(body(optimise = true))
            assertEquals(HttpStatusCode.ServiceUnavailable, r.status)
            assertContains(r.bodyAsText(), "no-route")
            assertEquals(1, p.requests.size)
        }
    }

    @Test fun aProviderFailureIs503WithRetryAfter() = run(Providers4Test { respond("down", HttpStatusCode.BadGateway) }) {
        val r = postJson(body(optimise = false))
        assertEquals(HttpStatusCode.ServiceUnavailable, r.status)
        assertNotNull(r.headers[HttpHeaders.RetryAfter])
    }

    @Test fun aRouteWithTheWrongLegCountIsUnavailable() = run(Providers4Test { json(OSRM_OK) }) {
        // OSRM_OK has no legs: never hand the client legs that don't match its stops.
        assertEquals(HttpStatusCode.ServiceUnavailable, postJson(body(optimise = false)).status)
    }

    @Test fun nearbyPositionsShareTheCachedAnswers() = run(osrm) {
        postJson(body(optimise = true))
        // You moved 3 m: the same coarsened points, so no new provider request.
        postJson(body(optimise = true, origin = """{"lat":18.92203,"lon":72.82583}"""))
        assertEquals(2, osrm.requests.size)
    }

    @Test fun theCapIsSixAMinutePerClientWithRetryAfter() = run(osrm) {
        repeat(6) { assertEquals(HttpStatusCode.OK, postJson(body(optimise = false)).status) }
        val seventh = postJson(body(optimise = false))
        assertEquals(HttpStatusCode.TooManyRequests, seventh.status)
        assertNotNull(seventh.headers[HttpHeaders.RetryAfter]?.toLongOrNull())
        assertEquals(HttpStatusCode.OK, postJson(body(optimise = false), client = "198.51.100.9").status)
        // The single-leg route has its own cap and is not used up.
        val single = """{"from":$origin,"to":{"lat":18.9398,"lon":72.8347},"profile":"foot"}"""
        assertEquals(HttpStatusCode.OK, postJson(single, path = "/v1/route").status)
    }

    // Refused bodies still count against the cap (it is checked first), so this test lifts it.
    @Test fun onlyCoordinatesAndTheModeAreAccepted() = run(osrm, testConfig(limits = ClientLimits(multiRoutePerMinute = 100))) {
        // ADR-0012 point 4: no label, note, items, alarm data or trip id.
        val labelled = """{"origin":$origin,"stops":[{"lat":18.9398,"lon":72.8347,"label":"Grocer A"}],"profile":"foot"}"""
        assertEquals(HttpStatusCode.BadRequest, postJson(labelled).status)
        assertEquals(HttpStatusCode.BadRequest, postJson("""{"origin":$origin,"stops":$stops,"profile":"foot","tripId":"t1"}""").status)
        val eleven = "[" + List(11) { """{"lat":18.93,"lon":72.82}""" }.joinToString(",") + "]"
        assertEquals(HttpStatusCode.BadRequest, postJson("""{"origin":$origin,"stops":$eleven,"profile":"foot"}""").status)
        assertEquals(HttpStatusCode.BadRequest, postJson("""{"stops":[{"lat":18.93,"lon":72.82}],"profile":"foot"}""").status)
        assertEquals(HttpStatusCode.BadRequest, postJson("""{"origin":$origin,"stops":[],"profile":"foot"}""").status)
        assertEquals(HttpStatusCode.BadRequest, postJson(body(optimise = true, profile = "rail")).status)
        assertEquals(HttpStatusCode.BadRequest, postJson("""{"origin":{"lat":91,"lon":0},"stops":$stops,"profile":"foot"}""").status)
        val inUrl = postJson(body(optimise = true), path = "/v1/route/multi?lat=18.92")
        assertEquals(HttpStatusCode.BadRequest, inUrl.status)
        assertFalse(inUrl.bodyAsText().contains("18.92"), "a problem never echoes the input")
        assertTrue(osrm.requests.isEmpty())
    }
}
