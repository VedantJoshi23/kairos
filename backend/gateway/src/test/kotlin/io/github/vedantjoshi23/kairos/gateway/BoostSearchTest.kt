package io.github.vedantjoshi23.kairos.gateway

import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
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
import kotlinx.serialization.decodeFromString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The search boost query (FEAT-PROVIDER-GATEWAY v1.2.1 §3; ADR-0014 point 1; tiers from
 * FEAT-PLACE-SEARCH v1.2.0): one tag-filtered Photon query beside the primary one, merged after
 * it, never failing the search, paced and cached with the primary.
 */
class BoostSearchTest {
    private fun run(providers: Providers4Test, config: GatewayConfig = testConfig(), clock: Clock = Clock.SYSTEM, block: suspend ApplicationTestBuilder.(Gateway) -> Unit) = testApplication {
        val gateway = Gateway(config, providers.engine, clock)
        application { gatewayModule(gateway) }
        block(gateway)
    }

    private suspend fun ApplicationTestBuilder.search(q: String, boost: String? = "RAIL", bias: Pair<Double, Double>? = Secret.LAT to Secret.LON): HttpResponse = client.post("/v1/search") {
        contentType(ContentType.Application.Json)
        header(HttpHeaders.XForwardedFor, "203.0.113.7")
        val b = boost?.let { ""","boost":"$it"""" } ?: ""
        val biasJson = bias?.let { ""","bias":{"lat":${it.first},"lon":${it.second}}""" } ?: ""
        setBody("""{"q":"$q"$biasJson$b}""")
    }

    private suspend fun HttpResponse.answer(): SearchResponse = GatewayJson.decodeFromString(bodyAsText())

    private fun HttpRequestData.isBoost() = url.parameters.getAll("osm_tag") != null

    /** The primary answer: a suburb and the station; the boost answer: the station again, a stop and the metro. */
    private val providers = { Providers4Test { req -> json(if (req.isBoost()) PHOTON_BOOST else PHOTON_PRIMARY) } }

    @Test fun railSendsOneTaggedQueryAndMergesItsNewPlacesAfterThePrimary() {
        val p = providers()
        run(p) {
            val r = search("andheri")
            assertEquals(HttpStatusCode.OK, r.status)
            val a = r.answer()
            assertEquals(2, a.primaryCount)
            assertTrue(a.boostApplied)
            assertEquals(listOf("place" to "suburb", "railway" to "station", "railway" to "stop", "railway" to "station"), a.results.map { it.osmKey to it.osmValue })
            assertEquals(listOf(72.8465, 72.8495, 72.8481), a.results.drop(1).map { it.lon }, "the repeated station is dropped from the extras")
            assertEquals(2, p.requests.size)
            val boost = p.requests.single { it.isBoost() }
            assertEquals("andheri", boost.url.parameters["q"])
            assertEquals("5", boost.url.parameters["limit"])
            assertEquals("28.61", boost.url.parameters["lat"], "the boost query gets the coarse bias too")
            assertEquals(Providers.BOOST_TAGS.getValue(Boost.RAIL), boost.url.parameters.getAll("osm_tag"))
            assertTrue("railway:stop" in boost.url.parameters.getAll("osm_tag")!!)
            assertTrue(boost.url.parameters.getAll("osm_tag")!!.none { it.startsWith("public_transport") }, "v1.2.0: no public_transport filter")
            assertEquals("24", p.requests.single { !it.isBoost() }.url.parameters["limit"], "a biased search over-fetches 3x, then keeps the near ones first")
        }
    }

    private fun feature(lon: Double, lat: Double, key: String, value: String) =
        """{"type":"Feature","geometry":{"type":"Point","coordinates":[$lon,$lat]},"properties":{"name":"Hauptbahnhof","city":"X","osm_key":"$key","osm_value":"$value"}}"""

    private fun collection(vararg f: String) = """{"type":"FeatureCollection","features":[${f.joinToString(",")}]}"""

    private val berlinPrimary = collection(feature(13.37, 52.52, "railway", "station"))
    private val hamburgPrimary = collection(feature(9.99, 53.55, "railway", "station"))
    private val farExtras = collection(
        feature(13.40, 52.50, "railway", "stop"), // Berlin
        feature(5.12, 52.09, "highway", "bus_stop"), // the Netherlands
        feature(-0.12, 51.50, "highway", "bus_stop"), // England
    )

    private fun extrasFor(primary: String, bias: Pair<Double, Double>?, block: (List<Double>) -> Unit) {
        val p = Providers4Test { req -> json(if (req.isBoost()) farExtras else primary) }
        run(p) {
            val a = search("hauptbahnhof", "ROAD", bias).answer()
            assertEquals(1, a.primaryCount, "the primary results are never touched")
            assertTrue(a.boostApplied)
            block(a.results.drop(a.primaryCount).map { it.lon })
        }
    }

    /** DIV-033: with a bias and a nearby primary result, far extras are dropped (bug 21). */
    @Test fun aBerlinPrimaryDropsTheExtrasFromTheNetherlandsAndEngland() =
        extrasFor(berlinPrimary, 52.52 to 13.40) { assertEquals(listOf(13.40), it) }

    @Test fun anAllFarPrimaryKeepsTheExtras() =
        extrasFor(hamburgPrimary, 52.52 to 13.40) { assertEquals(listOf(13.40, 5.12, -0.12), it) }

    @Test fun noBiasKeepsEveryExtra() =
        extrasFor(berlinPrimary, null) { assertEquals(listOf(13.40, 5.12, -0.12), it) }

    @Test fun eachModeFiltersByItsOwnTiers() {
        val expected = mapOf(
            "ROAD" to listOf("amenity:bus_station", "highway:bus_stop", "amenity:parking", "amenity:fuel", "amenity:taxi"),
            "CYCLE" to listOf("amenity:bicycle_rental", "amenity:bicycle_parking", "shop:bicycle", "amenity:bicycle_repair_station"),
        )
        for ((mode, tags) in expected) {
            val p = providers()
            run(p) {
                assertTrue(search("andheri", mode).answer().boostApplied)
                assertEquals(tags, p.requests.single { it.isBoost() }.url.parameters.getAll("osm_tag"), mode)
            }
        }
    }

    @Test fun walkNoneAndAbsentBoostSendTheQueryAlone() {
        for (mode in listOf("WALK", "NONE", null)) {
            val p = providers()
            run(p) {
                val a = search("andheri", mode).answer()
                assertFalse(a.boostApplied)
                assertEquals(a.results.size, a.primaryCount)
                assertEquals(1, p.requests.size, "one Photon request for $mode")
            }
        }
    }

    @Test fun anUnknownBoostIsRejected() {
        val p = providers()
        run(p) {
            assertEquals(HttpStatusCode.BadRequest, search("andheri", "TRAIN").status)
            assertEquals(HttpStatusCode.BadRequest, search("andheri", "rail").status)
            assertTrue(p.requests.isEmpty())
        }
    }

    @Test fun aFailingBoostQueryReturnsThePrimaryResultsAndSkipsTheBoostForAMinute() {
        val clock = FakeClock()
        val p = Providers4Test { req -> if (req.isBoost()) respond("bad gateway", HttpStatusCode.BadGateway) else json(PHOTON_PRIMARY) }
        run(p, clock = clock) { gateway ->
            val first = search("andheri")
            assertEquals(HttpStatusCode.OK, first.status)
            val a = first.answer()
            assertFalse(a.boostApplied)
            assertEquals(2, a.primaryCount)
            assertEquals(2, a.results.size)
            assertEquals(1, gateway.metrics.value("search_boost_failed_total", Providers.PHOTON))
            // A 5xx in the last 60 s: the next search sends no boost query.
            val second = search("dadar").answer()
            assertFalse(second.boostApplied)
            assertEquals(3, p.requests.size)
            assertEquals(1, gateway.metrics.value("search_boost_skipped_total", Providers.PHOTON))
            clock.now += Providers.BOOST_TROUBLE_WINDOW_MS
            search("kalupur")
            assertEquals(5, p.requests.size, "a minute later the boost query is sent again")
        }
    }

    @Test fun aSlowBoostQueryTimesOutAndThePrimaryResultsGoAlone() {
        val p = Providers4Test { req ->
            if (req.isBoost()) delay(5_000)
            json(if (req.isBoost()) PHOTON_BOOST else PHOTON_PRIMARY)
        }
        // Past the gateway's boost budget, before the provider timeout.
        run(p, testConfig(timeoutMs = 4_000).copy(boostTimeoutMs = 300)) {
            val r = search("andheri")
            assertEquals(HttpStatusCode.OK, r.status)
            val a = r.answer()
            assertFalse(a.boostApplied)
            assertEquals(2, a.results.size)
        }
        // Past the provider timeout.
        run(p, testConfig(timeoutMs = 200)) {
            val a = search("andheri").answer()
            assertFalse(a.boostApplied)
            assertEquals(2, a.results.size)
        }
    }

    @Test fun aPrimaryFailureFailsTheSearchEvenWhenTheBoostAnswers() {
        val p = Providers4Test { req -> if (req.isBoost()) json(PHOTON_BOOST) else respond("", HttpStatusCode.ServiceUnavailable) }
        run(p) {
            assertEquals(HttpStatusCode.ServiceUnavailable, search("andheri").status)
        }
    }

    @Test fun aProvider429SkipsTheBoostQueryAndCoolsPhotonOff() {
        var throttle = true
        val p = Providers4Test { req -> if (throttle && !req.isBoost()) respond("", HttpStatusCode.TooManyRequests) else json(PHOTON_PRIMARY) }
        val clock = FakeClock()
        run(p, clock = clock) {
            assertEquals(HttpStatusCode.ServiceUnavailable, search("andheri", boost = null).status)
            throttle = false
            // Cooled off: nothing is sent at all.
            assertEquals(HttpStatusCode.ServiceUnavailable, search("dadar").status)
            assertEquals(1, p.requests.size)
            // Cooled off, and the 429 is a minute old: both queries go again.
            clock.now += ProviderPacing().coolOffMs
            assertTrue(search("kalupur").answer().boostApplied)
            assertEquals(3, p.requests.size)
        }
    }

    @Test fun aQueueAtPhotonSkipsTheBoostQuery() {
        // Photon paced at 2 requests a second on a clock that stands still: the first search's two
        // requests take the next two slots, so the second search finds a queue and sends no boost.
        val clock = FakeClock()
        val p = providers()
        run(p, testConfig().copy(pacing = ProviderPacing(photonIntervalMs = 500, nominatimIntervalMs = 0, osrmIntervalMs = 0)), clock) { gateway ->
            assertTrue(search("andheri").answer().boostApplied)
            assertFalse(gateway.providers.photon.idle(), "two slots are taken")
            val second = search("dadar").answer()
            assertFalse(second.boostApplied)
            assertEquals(3, p.requests.size)
        }
    }

    @Test fun bothQueriesAreCachedUnderTheCoarseBias() {
        val p = providers()
        run(p) {
            val first = search("andheri").bodyAsText()
            val again = search("Andheri ").bodyAsText()
            assertEquals(first, again)
            assertEquals(2, p.requests.size, "the second search is answered from the caches")
            assertTrue(search("andheri", "ROAD").answer().boostApplied)
            assertEquals(3, p.requests.size, "Road has its own boost cache entry; the primary is cached")
        }
    }

    @Test fun theBoostCountsAsOneClientRequest() {
        val p = providers()
        run(p, testConfig(limits = ClientLimits(searchPerMinute = 2))) {
            assertEquals(HttpStatusCode.OK, search("andheri").status)
            assertEquals(HttpStatusCode.OK, search("dadar").status)
            assertEquals(HttpStatusCode.TooManyRequests, search("kalupur").status)
            assertEquals(4, p.requests.size)
        }
    }
}
