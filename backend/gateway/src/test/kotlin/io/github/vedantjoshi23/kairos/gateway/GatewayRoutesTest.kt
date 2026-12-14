package io.github.vedantjoshi23.kairos.gateway

import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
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
import kotlinx.coroutines.delay
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class GatewayRoutesTest {
    private fun run(providers: Providers4Test, config: GatewayConfig = testConfig(), block: suspend ApplicationTestBuilder.(Gateway) -> Unit) = testApplication {
        val gateway = Gateway(config, providers.engine)
        application { gatewayModule(gateway) }
        block(gateway)
    }

    private suspend fun ApplicationTestBuilder.postJson(path: String, body: String, client: String = "203.0.113.7"): HttpResponse =
        this.client.post(path) {
            contentType(ContentType.Application.Json)
            header(HttpHeaders.XForwardedFor, client)
            setBody(body)
        }

    private val search = """{"q":"new delhi","bias":{"lat":${Secret.LAT},"lon":${Secret.LON}}}"""

    @Test fun healthAnswers() = run(Providers4Test { json(PHOTON_EMPTY) }) {
        val r = client.get("/health")
        assertEquals(HttpStatusCode.OK, r.status)
        assertContains(r.bodyAsText(), "\"ok\"")
    }

    @Test fun searchReturnsPlacesWithAttributionAndSendsACoarseBiasAndOurUserAgent() {
        val p = Providers4Test { json(PHOTON_ONE) }
        run(p) {
            val r = postJson("/v1/search", search)
            assertEquals(HttpStatusCode.OK, r.status)
            val body = r.bodyAsText()
            assertContains(body, "\"name\":\"New Delhi\"")
            assertContains(body, "\"osmKey\":\"railway\"")
            assertContains(body, "\"attribution\":\"${Attribution.PHOTON}\"")
            val sent = p.requests.single()
            assertEquals("photon.test", sent.url.host)
            assertEquals("/api", sent.url.encodedPath)
            assertEquals("new delhi", sent.url.parameters["q"])
            // ADR-0004 round 1: the bias reaches Photon coarsened to about 1 km.
            assertEquals("28.61", sent.url.parameters["lat"])
            assertEquals("77.21", sent.url.parameters["lon"])
            assertEquals(GatewayConfig.DEFAULT_USER_AGENT, sent.headers[HttpHeaders.UserAgent])
            assertEquals("no-store", r.headers[HttpHeaders.CacheControl])
        }
    }

    @Test fun nearbyBiasesShareOneCachedAnswer() {
        val p = Providers4Test { json(PHOTON_ONE) }
        run(p) {
            postJson("/v1/search", search)
            postJson("/v1/search", """{"q":"New Delhi ","bias":{"lat":28.6141,"lon":77.2088}}""")
            assertEquals(1, p.requests.size)
        }
    }

    @Test fun coordinatesInTheUrlAreRefusedAndNeverForwarded() {
        val p = Providers4Test { json(PHOTON_ONE) }
        run(p) {
            val r = postJson("/v1/search?lat=${Secret.LAT}&lon=${Secret.LON}", search)
            assertEquals(HttpStatusCode.BadRequest, r.status)
            assertEquals("application/problem+json", r.headers[HttpHeaders.ContentType]?.substringBefore(';'))
            assertTrue(p.requests.isEmpty())
        }
    }

    @Test fun unknownFieldsAndBadValuesAreRejected() {
        val p = Providers4Test { json(PHOTON_ONE) }
        run(p) {
            // FEAT-PROVIDER-GATEWAY §3: no labels, notes or trip ids ride along with a query.
            assertEquals(HttpStatusCode.BadRequest, postJson("/v1/search", """{"q":"cafe","label":"Home"}""").status)
            assertEquals(HttpStatusCode.BadRequest, postJson("/v1/search", """{"q":"ca"}""").status)
            assertEquals(HttpStatusCode.BadRequest, postJson("/v1/search", """{"q":"cafe","bias":{"lat":91,"lon":0}}""").status)
            assertEquals(HttpStatusCode.BadRequest, postJson("/v1/search", "not json").status)
            assertEquals(HttpStatusCode.BadRequest, postJson("/v1/route", """{"from":{"lat":1,"lon":1},"to":{"lat":1,"lon":2},"profile":"rail"}""").status)
            val noType = client.post("/v1/search") { setBody(search) }
            assertEquals(HttpStatusCode.UnsupportedMediaType, noType.status)
            val problem = postJson("/v1/search", """{"q":"cafe","note":"${Secret.LAT}"}""").bodyAsText()
            assertFalse(problem.contains(Secret.LAT.toString()), "a problem never echoes the input")
            assertTrue(p.requests.isEmpty())
        }
    }

    @Test fun perClientCapAnswers429WithRetryAfterAndOtherClientsGoOn() {
        val p = Providers4Test { json(PHOTON_ONE) }
        run(p, testConfig(limits = ClientLimits(searchPerMinute = 2))) {
            assertEquals(HttpStatusCode.OK, postJson("/v1/search", search).status)
            assertEquals(HttpStatusCode.OK, postJson("/v1/search", search).status)
            val third = postJson("/v1/search", search)
            assertEquals(HttpStatusCode.TooManyRequests, third.status)
            assertNotNull(third.headers[HttpHeaders.RetryAfter]?.toLongOrNull())
            assertEquals(HttpStatusCode.OK, postJson("/v1/search", search, client = "198.51.100.9").status)
        }
    }

    @Test fun aProvider429Becomes503AndCoolsTheProviderOff() {
        val p = Providers4Test { respond("slow down", HttpStatusCode.TooManyRequests) }
        run(p) {
            val first = postJson("/v1/search", search)
            assertEquals(HttpStatusCode.ServiceUnavailable, first.status)
            assertNotNull(first.headers[HttpHeaders.RetryAfter])
            assertEquals(HttpStatusCode.ServiceUnavailable, postJson("/v1/search", """{"q":"another"}""").status)
            assertEquals(1, p.requests.size, "nothing more goes to a provider that said 429")
        }
    }

    @Test fun aSlowProviderTimesOutTo503() {
        val p = Providers4Test {
            delay(5_000)
            json(PHOTON_ONE)
        }
        run(p, testConfig(timeoutMs = 200)) { gateway ->
            val r = postJson("/v1/search", search)
            assertEquals(HttpStatusCode.ServiceUnavailable, r.status)
            assertEquals(1, gateway.metrics.value("provider_errors_total", Providers.PHOTON))
        }
    }

    @Test fun routeReturnsLineDistanceAndDurationFromTheProfileUrl() {
        val p = Providers4Test { json(OSRM_OK) }
        run(p) {
            val r = postJson("/v1/route", """{"from":{"lat":${Secret.LAT},"lon":${Secret.LON}},"to":{"lat":28.6328,"lon":77.2195},"profile":"foot"}""")
            assertEquals(HttpStatusCode.OK, r.status)
            val body = r.bodyAsText()
            assertContains(body, "\"distanceM\":1234.5")
            assertContains(body, "\"durationS\":321.0")
            assertContains(body, "[28.6139,77.209]")
            assertContains(body, "\"fixTheMapUrl\"")
            val sent = p.requests.single().url
            assertEquals("osrm.test", sent.host)
            // Coarsened to 4 decimals (about 11 m), lon,lat order.
            assertEquals("/routed-foot/route/v1/driving/77.209,28.6139;77.2195,28.6328", sent.encodedPath)
            assertEquals("false", sent.parameters["steps"])
        }
    }

    @Test fun noRouteIs422() = run(Providers4Test { json(OSRM_NO_ROUTE, HttpStatusCode.BadRequest) }) {
        val r = postJson("/v1/route", """{"from":{"lat":1,"lon":1},"to":{"lat":1,"lon":2},"profile":"car"}""")
        assertEquals(HttpStatusCode.UnprocessableEntity, r.status)
    }

    @Test fun reverseFallsBackToNominatim() {
        val p = Providers4Test { req -> if (req.url.host == "photon.test") json(PHOTON_EMPTY) else json(NOMINATIM_ONE) }
        run(p) {
            val r = postJson("/v1/reverse", """{"point":{"lat":${Secret.LAT},"lon":${Secret.LON}}}""")
            assertEquals(HttpStatusCode.OK, r.status)
            val body = r.bodyAsText()
            assertContains(body, "\"name\":\"Janpath\"")
            assertContains(body, Attribution.NOMINATIM)
            assertEquals(listOf("photon.test", "nominatim.test"), p.requests.map { it.url.host })
            assertEquals("jsonv2", p.requests[1].url.parameters["format"])
        }
    }

    @Test fun metricsCountProviderRequests() = run(Providers4Test { json(PHOTON_ONE) }) {
        postJson("/v1/search", search)
        assertContains(client.get("/metrics").bodyAsText(), "kairos_gateway_provider_requests_total{provider=\"photon\"} 1")
    }
}
