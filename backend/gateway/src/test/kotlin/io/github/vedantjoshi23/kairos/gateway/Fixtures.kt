package io.github.vedantjoshi23.kairos.gateway

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.util.Collections

class FakeClock(var now: Long = 1_000_000) : Clock {
    override fun nowMs(): Long = now
}

/** A precise position whose digits must never appear in a log (Law 5). */
object Secret {
    const val LAT = 28.613912
    const val LON = 77.209023
    val fragments = listOf("28.6139", "77.2090", "28.61", "77.21", "77.20", "613912", "209023")
}

const val PHOTON_ONE = """{"type":"FeatureCollection","features":[{"type":"Feature",
  "geometry":{"type":"Point","coordinates":[77.2195,28.6328]},
  "properties":{"name":"New Delhi","city":"New Delhi","state":"Delhi","country":"India","osm_key":"railway","osm_value":"station","extent":[1,2,3,4]}}]}"""

/** "Andheri" as Photon answers it (EVD-080): the suburb and the station. */
const val PHOTON_PRIMARY = """{"type":"FeatureCollection","features":[
  {"type":"Feature","geometry":{"type":"Point","coordinates":[72.85,19.1197]},"properties":{"name":"Andheri","city":"Mumbai","osm_key":"place","osm_value":"suburb"}},
  {"type":"Feature","geometry":{"type":"Point","coordinates":[72.8465,19.1197]},"properties":{"name":"Andheri","city":"Mumbai","osm_key":"railway","osm_value":"station"}}]}"""

/** The Rail boost query's answer: the station again, a stop position and the metro station. */
const val PHOTON_BOOST = """{"type":"FeatureCollection","features":[
  {"type":"Feature","geometry":{"type":"Point","coordinates":[72.8465,19.1197]},"properties":{"name":"Andheri","city":"Mumbai","osm_key":"railway","osm_value":"station"}},
  {"type":"Feature","geometry":{"type":"Point","coordinates":[72.8495,19.12]},"properties":{"name":"Andheri","city":"Mumbai","osm_key":"railway","osm_value":"stop"}},
  {"type":"Feature","geometry":{"type":"Point","coordinates":[72.8481,19.1209]},"properties":{"name":"Andheri","city":"Mumbai","osm_key":"railway","osm_value":"station"}}]}"""

const val PHOTON_EMPTY = """{"type":"FeatureCollection","features":[]}"""

const val OSRM_OK = """{"code":"Ok","routes":[{"distance":1234.5,"duration":321.0,
  "geometry":{"type":"LineString","coordinates":[[77.2090,28.6139],[77.2100,28.6200],[77.2195,28.6328]]}}],"waypoints":[]}"""

/** A trip over 4 points (origin, then stops 0, 1, 2): visit stop 2, then 0, then 1. */
const val OSRM_TRIP = """{"code":"Ok","trips":[{"legs":[],"distance":9000,"duration":900}],"waypoints":[
  {"waypoint_index":0,"trips_index":0,"location":[72.8258,18.922]},
  {"waypoint_index":2,"trips_index":0,"location":[72.8347,18.9398]},
  {"waypoint_index":3,"trips_index":0,"location":[72.8311,18.9322]},
  {"waypoint_index":1,"trips_index":0,"location":[72.82,18.93]}]}"""

/** A route through 4 points, with 3 legs. */
const val OSRM_MULTI = """{"code":"Ok","routes":[{"distance":6000.0,"duration":4800.0,
  "geometry":{"type":"LineString","coordinates":[[72.8258,18.922],[72.82,18.93],[72.8347,18.9398],[72.8311,18.9322]]},
  "legs":[{"distance":1000.0,"duration":800.0},{"distance":2000.0,"duration":1600.0},{"distance":3000.0,"duration":2400.0}]}],"waypoints":[]}"""

/** A route between 2 points, with its one leg. */
const val OSRM_ONE_LEG = """{"code":"Ok","routes":[{"distance":1234.5,"duration":321.0,
  "geometry":{"type":"LineString","coordinates":[[72.8258,18.922],[72.8347,18.9398]]},
  "legs":[{"distance":1234.5,"duration":321.0}]}],"waypoints":[]}"""

const val OSRM_NO_TRIPS = """{"code":"NoTrips","message":"No trip visiting all destinations possible."}"""

const val OSRM_NO_ROUTE = """{"code":"NoRoute","message":"Impossible route between points"}"""

const val NOMINATIM_ONE = """{"place_id":1,"lat":"28.6139","lon":"77.2090","category":"highway","type":"residential",
  "name":"Janpath","display_name":"Janpath, New Delhi, Delhi, India"}"""

/** A MockEngine that records every request and answers with [handler]. */
class Providers4Test(val handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData) {
    val requests: MutableList<HttpRequestData> = Collections.synchronizedList(mutableListOf())
    val engine = MockEngine { request ->
        requests += request
        handler(request)
    }
}

fun MockRequestHandleScope.json(text: String, status: HttpStatusCode = HttpStatusCode.OK) =
    respond(text, status, headersOf(HttpHeaders.ContentType, "application/json"))

/** A test resource as text. */
fun fixture(path: String): String = requireNotNull(FakeClock::class.java.getResource("/$path")) { "missing fixture $path" }.readText()

/**
 * Real answers, trimmed (only the first intersection of each step kept), recorded 2026-12-14 for
 * EVD-089: FOSSGIS Valhalla `format=osrm` by car and the FOSSGIS OSRM demo `steps=true` on foot,
 * each from Colaba through two stops in Mumbai. © OpenStreetMap contributors, ODbL.
 */
val VALHALLA_2LEGS: String by lazy { fixture("guidance/valhalla-colaba-car-2legs.json") }
val OSRM_STEPS_2LEGS: String by lazy { fixture("guidance/osrm-colaba-foot-2legs.json") }

/** A config with no pacing gaps, so tests never wait on the 1 request/s slots. */
fun testConfig(
    limits: ClientLimits = ClientLimits(),
    timeoutMs: Long = 500,
    guidanceProvider: String = Providers.VALHALLA,
    guidanceFallback: Boolean = true,
) = GatewayConfig(
    photonUrl = "https://photon.test",
    nominatimUrl = "https://nominatim.test",
    osrmUrlTemplate = "https://osrm.test/routed-{profile}/route/v1/driving/",
    osrmTripUrlTemplate = "https://osrm.test/routed-{profile}/trip/v1/driving/",
    valhallaUrl = "https://valhalla.test",
    guidanceProvider = guidanceProvider,
    guidanceFallback = guidanceFallback,
    providerTimeoutMs = timeoutMs,
    limits = limits,
    pacing = ProviderPacing(photonIntervalMs = 0, nominatimIntervalMs = 0, osrmIntervalMs = 0),
)
