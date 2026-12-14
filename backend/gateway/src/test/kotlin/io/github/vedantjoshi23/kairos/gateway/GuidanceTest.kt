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
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * `POST /v1/route/guidance` (ADR-0013 points 5 and 6; FEAT-PROVIDER-GATEWAY v1.2.1 §3), end to
 * end through the Ktor module with the providers mocked (DIV-013): the schema contract for both
 * adapters, the server-side provider swap and fallback, the 4/min and 30/h caps, coarsened cache
 * keys, strict bodies and no guidance on Rail.
 */
class GuidanceTest {
    private fun run(providers: Providers4Test, config: GatewayConfig = testConfig(), clock: Clock = Clock.SYSTEM, block: suspend ApplicationTestBuilder.(Gateway) -> Unit) = testApplication {
        val gateway = Gateway(config, providers.engine, clock)
        application { gatewayModule(gateway) }
        block(gateway)
    }

    private suspend fun ApplicationTestBuilder.postJson(body: String, path: String = "/v1/route/guidance", client: String = "203.0.113.7"): HttpResponse =
        this.client.post(path) {
            contentType(ContentType.Application.Json)
            header(HttpHeaders.XForwardedFor, client)
            setBody(body)
        }

    /** Colaba, then two stops: the fixtures' trip. */
    private val origin = """{"lat":18.92201234,"lon":72.82581234}"""
    private val stops = """[{"lat":18.9268,"lon":72.8322},{"lat":18.9322,"lon":72.8311}]"""

    private fun body(profile: String = "car", origin: String = this.origin) = """{"origin":$origin,"stops":$stops,"profile":"$profile"}"""

    /** Valhalla on valhalla.test, OSRM on osrm.test, each with its recorded answer. */
    private fun both() = Providers4Test { req -> if (req.url.host == "valhalla.test") json(VALHALLA_2LEGS) else json(OSRM_STEPS_2LEGS) }

    private fun decode(text: String) = GuidanceJson.decodeFromString(GuidanceResponse.serializer(), text)

    // ---- The schema contract: the fields maplibre-navigation-android core 5.0.1 reads. ----

    /**
     * Checks the raw JSON against the SDK's DirectionsRoute (5.0.1 models): required fields
     * present with the right shapes, enum values it knows, a precision-6 polyline, [lon, lat]
     * positions, every non-arrival step with its maneuver text, a banner and a voice prompt.
     */
    private fun assertSdkContract(text: String, legs: Int) {
        val root = Json.parseToJsonElement(text).jsonObject
        listOf("attribution", "attributionUrl", "fixTheMapUrl", "provider", "profile").forEach { assertTrue(root[it] is JsonPrimitive, "missing $it") }
        val route = root.getValue("route").jsonObject
        assertEquals("en-US", route.getValue("voiceLocale").jsonPrimitive.content)
        val line = decodePolyline6(route.getValue("geometry").jsonPrimitive.content)
        assertTrue(line.size >= 2, "the route line decodes at precision 6")
        line.forEach { (lon, lat) -> assertTrue(lat in 18.9..18.95 && lon in 72.81..72.84, "[lon, lat] in Colaba: $lon, $lat") }
        listOf("distance", "duration", "weight").forEach { route.getValue(it).jsonPrimitive.double }
        route.getValue("weight_name").jsonPrimitive.content
        val legList = route.getValue("legs").jsonArray
        assertEquals(legs, legList.size, "one leg per stop")
        legList.forEachIndexed { li, legEl ->
            val leg = legEl.jsonObject
            leg.getValue("distance").jsonPrimitive.double
            leg.getValue("summary").jsonPrimitive.content
            val steps = leg.getValue("steps").jsonArray.map { it.jsonObject }
            assertEquals("depart", steps.first().maneuver()["type"]!!.jsonPrimitive.content, "leg $li starts with depart")
            assertEquals("arrive", steps.last().maneuver()["type"]!!.jsonPrimitive.content, "leg $li ends with arrive")
            steps.forEachIndexed { si, step ->
                val where = "leg $li step $si"
                assertTrue(decodePolyline6(step.getValue("geometry").jsonPrimitive.content).isNotEmpty(), "$where geometry")
                val distance = step.getValue("distance").jsonPrimitive.double
                step.getValue("duration").jsonPrimitive.double
                step.getValue("weight").jsonPrimitive.double
                step.getValue("name").jsonPrimitive.content
                assertContains(setOf("driving", "walking", "cycling", "ferry", "train", "unaccessible"), step.getValue("mode").jsonPrimitive.content)
                val m = step.maneuver()
                val loc = m.getValue("location").jsonArray.map { it.jsonPrimitive.double }
                assertEquals(2, loc.size, "$where location is [lon, lat]")
                assertTrue(loc[0] in 72.81..72.84 && loc[1] in 18.9..18.95, "$where location order")
                m.getValue("bearing_before").jsonPrimitive.double
                m.getValue("bearing_after").jsonPrimitive.double
                assertContains(MANEUVER_TYPES, m.getValue("type").jsonPrimitive.content, where)
                m["modifier"]?.let { assertContains(MODIFIERS, it.jsonPrimitive.content, where) }
                assertTrue(m.getValue("instruction").jsonPrimitive.content.isNotBlank(), "$where instruction")
                val voice = step.getValue("voiceInstructions").jsonArray.map { it.jsonObject }
                val banners = step.getValue("bannerInstructions").jsonArray.map { it.jsonObject }
                if (si == steps.lastIndex) {
                    assertTrue(voice.isEmpty() && banners.isEmpty(), "$where: nothing after the arrival")
                } else {
                    assertTrue(voice.isNotEmpty(), "$where has a voice prompt")
                    assertTrue(banners.isNotEmpty(), "$where has a banner")
                }
                voice.forEach { v ->
                    assertTrue(v.getValue("distanceAlongGeometry").jsonPrimitive.double >= 0)
                    assertTrue(v.getValue("announcement").jsonPrimitive.content.isNotBlank())
                    val ssml = v.getValue("ssmlAnnouncement").jsonPrimitive.content
                    assertTrue(ssml.startsWith("<speak>") && ssml.endsWith("</speak>"), "$where ssml")
                }
                banners.forEach { b ->
                    assertTrue(b.getValue("distanceAlongGeometry").jsonPrimitive.double <= distance + 1, "$where banner within the step")
                    val primary = b.getValue("primary").jsonObject
                    assertTrue(primary.getValue("text").jsonPrimitive.content.isNotBlank())
                    assertTrue(primary.getValue("components").jsonArray.isNotEmpty())
                    primary["type"]?.let { assertContains(MANEUVER_TYPES, it.jsonPrimitive.content) }
                    primary["modifier"]?.let { assertContains(MODIFIERS, it.jsonPrimitive.content) }
                }
                step["intersections"]?.jsonArray?.forEach { x -> assertEquals(2, x.jsonObject.getValue("location").jsonArray.size) }
            }
        }
        // Normalised: the provider's own extras never pass through.
        listOf("via_waypoints", "admins", "turn_weight", "turn_duration", "waypoints", "\"code\"").forEach { assertFalse(text.contains(it), "no $it") }
        assertFalse(text.contains(":null"), "absent fields are left out, not null")
    }

    private fun JsonObject.maneuver() = getValue("maneuver").jsonObject

    @Test fun valhallaAnswersInTheSdkSchema() {
        val p = both()
        run(p) {
            val r = postJson(body("car"))
            assertEquals(HttpStatusCode.OK, r.status)
            val text = r.bodyAsText()
            assertSdkContract(text, legs = 2)
            val answer = decode(text)
            assertEquals("valhalla", answer.provider)
            assertEquals(Attribution.VALHALLA, answer.attribution)
            assertEquals(Attribution.FIX_THE_MAP, answer.fixTheMapUrl)
            // Valhalla's own English is kept.
            val first = answer.route.legs[0].steps[0]
            assertEquals("Drive north.", first.maneuver.instruction)
            assertEquals("Turn left onto General Jagannath Bhosale Marg.", first.voiceInstructions.last().announcement)
            assertEquals("General Jagannath Bhosale Marg", first.bannerInstructions.single().primary.text)
            val rotary = answer.route.legs[1].steps.first { it.maneuver.type == "rotary" }
            assertEquals(1, rotary.maneuver.exit)
            // One request, to Valhalla only: coarsened to 4 decimals, a break at every point, OSRM format with text.
            val sent = p.requests.single().url
            assertEquals("/route", sent.encodedPath)
            val query = Json.parseToJsonElement(sent.parameters["json"]!!).jsonObject
            assertEquals("auto", query.getValue("costing").jsonPrimitive.content)
            assertEquals("osrm", query.getValue("format").jsonPrimitive.content)
            assertEquals("polyline6", query.getValue("shape_format").jsonPrimitive.content)
            assertEquals("true", query.getValue("voice_instructions").jsonPrimitive.content)
            assertEquals("true", query.getValue("banner_instructions").jsonPrimitive.content)
            val locations = query.getValue("locations").jsonArray.map { it.jsonObject }
            assertEquals(3, locations.size)
            assertEquals(18.922, locations[0].getValue("lat").jsonPrimitive.double)
            assertEquals(72.8258, locations[0].getValue("lon").jsonPrimitive.double)
            assertTrue(locations.all { it.getValue("type").jsonPrimitive.content == "break" })
        }
    }

    @Test fun osrmAnswersInTheSameSchemaWithTheGatewaysEnglish() {
        val p = both()
        run(p, testConfig(guidanceProvider = Providers.OSRM)) {
            val r = postJson(body("foot"))
            assertEquals(HttpStatusCode.OK, r.status)
            val text = r.bodyAsText()
            assertSdkContract(text, legs = 2)
            val answer = decode(text)
            assertEquals("osrm", answer.provider)
            assertEquals(Attribution.OSRM, answer.attribution)
            val (leg0, leg1) = answer.route.legs
            val s0 = leg0.steps[0]
            assertEquals("Head south", s0.maneuver.instruction)
            assertEquals(
                listOf(386.1 to "Head south.", 100.0 to "In 100 meters, make a sharp left.", 30.0 to "Make a sharp left."),
                s0.voiceInstructions.map { it.distanceAlongGeometry to it.announcement },
            )
            assertEquals("<speak>Head south.</speak>", s0.voiceInstructions.first().ssmlAnnouncement)
            assertEquals(BannerTextDto("Make a sharp left", listOf(BannerComponentDto("Make a sharp left", "text")), "turn", "sharp left"), s0.bannerInstructions.single().primary)
            val s1 = leg0.steps[1]
            assertEquals("Make a sharp left", s1.maneuver.instruction)
            assertEquals(listOf("Turn left onto Captain Prakash Pethe Marg."), s1.voiceInstructions.map { it.announcement })
            assertEquals("Captain Prakash Pethe Marg", s1.bannerInstructions.single().primary.text)
            assertEquals("You have arrived at your stop", leg0.steps.last().maneuver.instruction)
            assertEquals("Your stop", leg0.steps[leg0.steps.lastIndex - 1].bannerInstructions.single().primary.text)
            assertEquals("Head north", leg1.steps[0].maneuver.instruction)
            assertEquals("You have arrived at your destination", leg1.steps.last().maneuver.instruction)
            assertEquals("At the end of the road, turn left onto Kaikhushru Dubash Marg", leg1.steps[2].maneuver.instruction)
            // Generated prompts fall inside their step, nearest last.
            answer.route.legs.flatMap { it.steps }.forEach { s ->
                val at = s.voiceInstructions.map { it.distanceAlongGeometry }
                assertEquals(at.sortedDescending(), at)
                assertEquals(at.distinct(), at)
                assertTrue(at.all { it <= s.distance }, "prompts within ${s.distance}: $at")
            }
            val sent = p.requests.single().url
            assertEquals("osrm.test", sent.host)
            assertEquals("/routed-foot/route/v1/driving/72.8258,18.922;72.8322,18.9268;72.8311,18.9322", sent.encodedPath)
            assertEquals("true", sent.parameters["steps"])
            assertEquals("polyline6", sent.parameters["geometries"])
            assertEquals("full", sent.parameters["overview"])
        }
    }

    // ---- The provider swap is a server setting (DOM-GATEWAY Invariant 4). ----

    @Test fun swappingTheProviderOnTheServerKeepsTheAppsSchema() {
        val answers = listOf(Providers.VALHALLA, Providers.OSRM).map { provider ->
            var answer: GuidanceResponse? = null
            run(both(), testConfig(guidanceProvider = provider)) {
                val r = postJson(body("car"))
                assertEquals(HttpStatusCode.OK, r.status)
                assertSdkContract(r.bodyAsText(), legs = 2)
                answer = decode(r.bodyAsText())
            }
            assertNotNull(answer)
        }
        assertEquals(listOf("valhalla", "osrm"), answers.map { it.provider })
        // The same request, the same response type and shape: only the content differs.
        answers.forEach { a ->
            assertEquals("car", a.profile)
            assertEquals(2, a.route.legs.size)
            assertEquals("en-US", a.route.voiceLocale)
        }
        assertEquals(GatewayConfig.GUIDANCE_PROVIDERS, setOf("valhalla", "osrm"))
        assertEquals(Providers.OSRM, GatewayConfig.fromEnv(mapOf("KAIROS_GUIDANCE_PROVIDER" to "OSRM")).guidanceProvider)
        assertEquals(Providers.VALHALLA, GatewayConfig.fromEnv(mapOf("KAIROS_GUIDANCE_PROVIDER" to "mapbox")).guidanceProvider, "only a free provider can be chosen")
        assertEquals(Providers.VALHALLA, GatewayConfig.fromEnv(emptyMap()).guidanceProvider)
    }

    @Test fun anUnavailableProviderFallsBackToTheOther() {
        val p = Providers4Test { req -> if (req.url.host == "valhalla.test") respond("down", HttpStatusCode.BadGateway) else json(OSRM_STEPS_2LEGS) }
        run(p) { gateway ->
            val r = postJson(body("foot"))
            assertEquals(HttpStatusCode.OK, r.status)
            assertEquals("osrm", decode(r.bodyAsText()).provider)
            assertEquals(listOf("valhalla.test", "osrm.test"), p.requests.map { it.url.host })
            assertEquals(1, gateway.metrics.value("guidance_fallback_total", Providers.OSRM))
        }
    }

    @Test fun anAnswerWithTheWrongLegCountIsUnavailableAndFallsBack() {
        val oneLeg = Providers4Test { req -> if (req.url.host == "valhalla.test") json(VALHALLA_2LEGS) else json(OSRM_STEPS_2LEGS) }
        val single = """{"origin":$origin,"stops":[{"lat":18.9268,"lon":72.8322}],"profile":"car"}"""
        run(oneLeg) {
            // Both fixtures have two legs: neither may be handed to a one-stop trip.
            val r = postJson(single)
            assertEquals(HttpStatusCode.ServiceUnavailable, r.status)
            assertNotNull(r.headers[HttpHeaders.RetryAfter])
            assertEquals(2, oneLeg.requests.size)
        }
    }

    @Test fun withoutFallbackAnUnavailableProviderIs503() {
        val p = Providers4Test { respond("down", HttpStatusCode.BadGateway) }
        run(p, testConfig(guidanceFallback = false)) {
            val r = postJson(body())
            assertEquals(HttpStatusCode.ServiceUnavailable, r.status)
            assertContains(r.bodyAsText(), "provider-unavailable")
            assertEquals(1, p.requests.size)
        }
    }

    @Test fun noRouteIs422AndNeedsNoFallback() {
        val p = Providers4Test { json("""{"code":"NoSegment","message":"One of the supplied input coordinates could not snap to street segment."}""", HttpStatusCode.BadRequest) }
        run(p) {
            val r = postJson(body())
            assertEquals(HttpStatusCode.UnprocessableEntity, r.status)
            assertContains(r.bodyAsText(), "no-route")
            assertEquals(1, p.requests.size)
        }
    }

    @Test fun aThrottledProviderIsBusyAndCoolsTheFossgisRoutingGate() {
        val p = Providers4Test { respond("", HttpStatusCode.TooManyRequests) }
        run(p) { gateway ->
            val r = postJson(body())
            assertEquals(HttpStatusCode.ServiceUnavailable, r.status)
            assertContains(r.bodyAsText(), "provider-busy")
            assertEquals(1, p.requests.size, "no fallback into the same operator's servers")
            // Valhalla and OSRM share one pace: Valhalla's 429 cools the OSRM routes too (KC-248).
            assertTrue(gateway.providers.osrm.coolingOff())
        }
    }

    @Test fun nearbyPositionsShareTheCachedAnswer() {
        val p = both()
        run(p) {
            assertEquals(HttpStatusCode.OK, postJson(body()).status)
            // You moved 3 m: the same coarsened points, so no new provider request.
            assertEquals(HttpStatusCode.OK, postJson(body(origin = """{"lat":18.92203,"lon":72.82583}""")).status)
            assertEquals(1, p.requests.size)
        }
    }

    // ---- Caps (ADR-0013 point 6). ----

    @Test fun theCapsAreFourAMinuteAndThirtyAnHourPerClient() {
        val clock = FakeClock()
        run(both(), clock = clock) {
            repeat(4) { assertEquals(HttpStatusCode.OK, postJson(body()).status) }
            val fifth = postJson(body())
            assertEquals(HttpStatusCode.TooManyRequests, fifth.status)
            assertTrue(fifth.headers[HttpHeaders.RetryAfter]!!.toLong() in 1..60)
            assertEquals(HttpStatusCode.OK, postJson(body(), client = "198.51.100.9").status, "another client has its own caps")
            // Other routes keep their own caps.
            val multi = """{"origin":$origin,"stops":$stops,"profile":"car"}"""
            assertTrue(postJson(multi, path = "/v1/route/multi").status != HttpStatusCode.TooManyRequests)
            // 26 more in the next minutes reach 30 in the hour; the 31st waits for the hour.
            var ok = 4
            while (ok < 30) {
                clock.now += 61_000
                repeat(minOf(4, 30 - ok)) {
                    assertEquals(HttpStatusCode.OK, postJson(body()).status, "request ${ok + 1}")
                    ok++
                }
            }
            clock.now += 61_000
            val over = postJson(body())
            assertEquals(HttpStatusCode.TooManyRequests, over.status)
            assertTrue(over.headers[HttpHeaders.RetryAfter]!!.toLong() > 60, "the hourly cap: ${over.headers[HttpHeaders.RetryAfter]}")
            clock.now += 3_600_000
            assertEquals(HttpStatusCode.OK, postJson(body()).status)
        }
    }

    // ---- Strict bodies (ADR-0013 point 7; Law 5) and no guidance on Rail. ----

    @Test fun onlyCoordinatesAndAWalkBikeOrCarModeAreAccepted() {
        val p = both()
        run(p, testConfig(limits = ClientLimits(guidancePerMinute = 100, guidancePerHour = 100))) {
            val rail = postJson(body("rail"))
            assertEquals(HttpStatusCode.BadRequest, rail.status)
            assertContains(rail.bodyAsText(), "no guidance on Rail")
            assertEquals(HttpStatusCode.BadRequest, postJson("""{"origin":$origin,"stops":[{"lat":18.9268,"lon":72.8322,"label":"Grocer A"}],"profile":"foot"}""").status)
            assertEquals(HttpStatusCode.BadRequest, postJson("""{"origin":$origin,"stops":$stops,"profile":"foot","tripId":"t1"}""").status)
            assertEquals(HttpStatusCode.BadRequest, postJson("""{"stops":$stops,"profile":"foot"}""").status, "the origin is required")
            assertEquals(HttpStatusCode.BadRequest, postJson("""{"origin":$origin,"stops":[],"profile":"foot"}""").status)
            val eleven = "[" + List(11) { """{"lat":18.93,"lon":72.82}""" }.joinToString(",") + "]"
            assertEquals(HttpStatusCode.BadRequest, postJson("""{"origin":$origin,"stops":$eleven,"profile":"foot"}""").status)
            assertEquals(HttpStatusCode.BadRequest, postJson("""{"origin":{"lat":91,"lon":0},"stops":$stops,"profile":"foot"}""").status)
            val inUrl = postJson(body(), path = "/v1/route/guidance?lat=18.92")
            assertEquals(HttpStatusCode.BadRequest, inUrl.status)
            assertFalse(inUrl.bodyAsText().contains("18.92"), "a problem never echoes the input")
            assertTrue(p.requests.isEmpty())
        }
    }

    // ---- The text generator. ----

    @Test fun theGatewaysEnglish() {
        assertEquals("Turn right onto MG Road", phrase("turn", "right", null, "MG Road", 0.0, true).now)
        assertEquals("turn right onto MG Road", phrase("turn", "right", null, "MG Road", 0.0, true).ahead)
        assertEquals("Make a U-turn", phrase("continue", "uturn", null, null, 0.0, true).now)
        assertEquals("Enter the roundabout and take the second exit onto Veer Nariman Road", phrase("roundabout", "right", 2, "Veer Nariman Road", 0.0, true).now)
        assertEquals("Take the exit on the left towards Pune", phrase("off ramp", "slight left", null, null, 0.0, true, "Pune").now)
        assertEquals("Keep right at the fork", phrase("fork", "slight right", null, null, 0.0, true).now)
        assertEquals("Head northeast on Marine Drive", phrase("depart", "left", null, "Marine Drive", 45.0, true).now)
        assertEquals(Phrase("You have arrived at your destination", "you will arrive at your destination"), phrase("arrive", null, null, null, 0.0, true))
        assertEquals("You have arrived at your stop", phrase("arrive", "left", null, null, 0.0, false).now)
        assertEquals("Continue", phrase("new name", "straight", null, null, 0.0, true).now)
        assertEquals("north", cardinal(359.0))
        assertEquals("west", cardinal(-90.0))
        assertEquals("third", ordinal(3))
        assertEquals("12th", ordinal(12))
        assertEquals("10 meters", spokenDistance(4.0))
        assertEquals("30 meters", spokenDistance(27.0))
        assertEquals("350 meters", spokenDistance(362.0))
        assertEquals("1 kilometer", spokenDistance(990.0))
        assertEquals("1.5 kilometers", spokenDistance(1_480.0))
        assertEquals("12 kilometers", spokenDistance(12_020.0))
    }

    @Test fun polylinesDecodeAtPrecisionSixAndBadOnesAreRefused() {
        // The Polyline Algorithm's own example: at precision 6 each value is a tenth of the precision-5 one.
        assertEquals(listOf(listOf(-120.2, 38.5), listOf(-120.95, 40.7), listOf(-126.453, 43.252)), decodePolyline6("_p~iF~ps|U_ulLnnqC_mqNvxq`@").map { p -> p.map { Coarse.round(it * 10, 4) } })
        assertEquals(emptyList<List<Double>>(), decodePolyline6("_p~iF~ps|U_ulL"))
        assertEquals(emptyList<List<Double>>(), decodePolyline6("\u0000\u0001"))
        val problems = listOf(
            parseGuidance("<html>", 1, "car", generateText = false),
            parseGuidance("""{"code":"InvalidQuery"}""", 1, "car", generateText = false),
            parseGuidance("""{"code":"Ok","routes":[{"geometry":"!!","distance":1,"duration":1,"legs":[]}]}""", 0, "car", generateText = false),
        )
        problems.forEach { assertEquals(Outcome.Unavailable, it) }
        assertEquals(Outcome.NoRoute, parseGuidance("""{"code":"NoRoute"}""", 1, "car", generateText = true))
        if (parseGuidance(VALHALLA_2LEGS, 2, "car", generateText = false) !is Outcome.Ok) fail("the Valhalla fixture parses")
        val valhallaAsJson = (parseGuidance(VALHALLA_2LEGS, 2, "car", generateText = false) as Outcome.Ok).value
        assertTrue(valhallaAsJson.legs.all { leg -> leg.steps.all { it.maneuver.location.size == 2 } })
        assertTrue(valhallaAsJson.legs[0].steps[0].intersections!!.first().bearings!!.first() >= 0)
    }
}
