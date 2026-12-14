package io.github.vedantjoshi23.kairos.gateway

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.double
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** A provider answer as the endpoints see it. */
sealed interface Outcome<out T> {
    data class Ok<T>(val value: T) : Outcome<T>

    /** Paced out, cooling off, or the provider said 429: try again shortly. */
    data object Busy : Outcome<Nothing>

    /** Timeout, network failure, 5xx or an unreadable answer. */
    data object Unavailable : Outcome<Nothing>

    /** OSRM found no route between the points. */
    data object NoRoute : Outcome<Nothing>
}

data class RouteResult(val distanceM: Double, val durationS: Double, val geometry: List<List<Double>>)

/**
 * The provider adapters (DOM-GATEWAY §2; ADR-0004): Photon for search and, first, reverse;
 * Nominatim as the reverse fallback, never for typeahead (KC-088); OSRM for single-leg routes.
 * Every call goes through its provider's [ProviderGate] and a coarsened-key cache.
 */
class Providers(private val config: GatewayConfig, private val upstream: Upstream, clock: Clock) {
    private val pacing = config.pacing
    val photon = ProviderGate(PHOTON, pacing.photonIntervalMs, pacing.maxQueueWaitMs, clock)
    val nominatim = ProviderGate(NOMINATIM, pacing.nominatimIntervalMs, pacing.maxQueueWaitMs, clock)
    val osrm = ProviderGate(OSRM, pacing.osrmIntervalMs, pacing.maxQueueWaitMs, clock)

    private val searchCache = TtlCache<String, List<PlaceDto>>(2_000, 10 * MINUTE, clock)
    private val reverseCache = TtlCache<String, Pair<PlaceDto, String>>(2_000, 60 * MINUTE, clock)
    private val routeCache = TtlCache<String, RouteResult>(1_000, 10 * MINUTE, clock)

    /** [bias] must already be coarsened. */
    suspend fun search(q: String, bias: Point?, limit: Int, lang: String?): Outcome<List<PlaceDto>> {
        val key = listOf(q.lowercase(), lang, bias?.lat, bias?.lon, limit).joinToString("|")
        searchCache.get(key)?.let { return Outcome.Ok(it) }
        val params = buildList {
            add("q" to q)
            add("limit" to limit.toString())
            lang?.let { add("lang" to it) }
            bias?.let {
                add("lat" to it.lat.plain())
                add("lon" to it.lon.plain())
            }
        }
        return when (val f = fetch(photon, "${config.photonUrl.trimEnd('/')}/api", params)) {
            is Fetch.Body -> parsePhoton(f.text)?.let { Outcome.Ok(it.also { r -> searchCache.put(key, r) }) } ?: Outcome.Unavailable
            else -> f.asFailure()
        }
    }

    /** Photon reverse first, then Nominatim (ADR-0004). [p] must already be coarsened. */
    suspend fun reverse(p: Point): Pair<Outcome<PlaceDto?>, String> {
        val key = "${p.lat}|${p.lon}"
        reverseCache.get(key)?.let { (place, attribution) -> return Outcome.Ok(place) to attribution }
        val coords = listOf("lat" to p.lat.plain(), "lon" to p.lon.plain())
        val first = fetch(photon, "${config.photonUrl.trimEnd('/')}/reverse", coords + ("limit" to "1"))
        val fromPhoton = (first as? Fetch.Body)?.let { parsePhoton(it.text) }?.firstOrNull()
        if (fromPhoton != null) {
            reverseCache.put(key, fromPhoton to Attribution.PHOTON)
            return Outcome.Ok(fromPhoton) to Attribution.PHOTON
        }
        val params = coords + listOf("format" to "jsonv2", "zoom" to "18", "addressdetails" to "0")
        val outcome = when (val f = fetch(nominatim, "${config.nominatimUrl.trimEnd('/')}/reverse", params)) {
            is Fetch.Body -> Outcome.Ok(parseNominatim(f.text)?.also { reverseCache.put(key, it to Attribution.NOMINATIM) })
            else -> f.asFailure()
        }
        return outcome to Attribution.NOMINATIM
    }

    /** [from] and [to] must already be coarsened. [profile] is foot, bike or car. */
    suspend fun route(from: Point, to: Point, profile: String): Outcome<RouteResult> {
        val key = listOf(profile, from.lat, from.lon, to.lat, to.lon).joinToString("|")
        routeCache.get(key)?.let { return Outcome.Ok(it) }
        val base = config.osrmUrlTemplate.replace("{profile}", profile)
        val url = "$base${from.lon.plain()},${from.lat.plain()};${to.lon.plain()},${to.lat.plain()}"
        val params = listOf("overview" to "simplified", "geometries" to "geojson", "alternatives" to "false", "steps" to "false")
        val f = fetch(osrm, url, params)
        val text = when (f) {
            is Fetch.Body -> f.text
            is Fetch.Status -> if (f.code == 400) f.text else return Outcome.Unavailable
            else -> return f.asFailure()
        }
        return when (val parsed = parseOsrm(text)) {
            is OsrmParsed.Route -> Outcome.Ok(parsed.result.also { routeCache.put(key, it) })
            OsrmParsed.NoRoute -> Outcome.NoRoute
            OsrmParsed.Invalid -> Outcome.Unavailable
        }
    }

    private suspend fun fetch(gate: ProviderGate, url: String, params: List<Pair<String, String>>): Fetch {
        if (!gate.acquire()) return Fetch.Busy
        val f = upstream.get(gate.provider, url, params)
        if (f == Fetch.Throttled) gate.coolOff(pacing.coolOffMs)
        return f
    }

    private fun Fetch.asFailure(): Outcome<Nothing> = when (this) {
        Fetch.Busy, Fetch.Throttled -> Outcome.Busy
        else -> Outcome.Unavailable
    }

    companion object {
        const val PHOTON = "photon"
        const val NOMINATIM = "nominatim"
        const val OSRM = "osrm"
        private const val MINUTE = 60_000L

        /** Route geometry is capped so a preview line stays small on the phone. */
        const val MAX_GEOMETRY_POINTS = 1_000
    }
}

private fun round6(v: Double) = Coarse.round(v, 6)

private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull?.takeIf { it.isNotBlank() }

/** Photon GeoJSON features to places; null if the text is not a feature collection. */
internal fun parsePhoton(text: String): List<PlaceDto>? = runCatching {
    val features = Json.parseToJsonElement(text).jsonObject["features"]?.jsonArray ?: return null
    features.mapNotNull { feature ->
        val o = feature as? JsonObject ?: return@mapNotNull null
        val c = (o["geometry"] as? JsonObject)?.get("coordinates") as? JsonArray ?: return@mapNotNull null
        val lon = c.getOrNull(0)?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
        val lat = c.getOrNull(1)?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
        val p = o["properties"] as? JsonObject ?: JsonObject(emptyMap())
        val street = listOfNotNull(p.str("street"), p.str("housenumber")).joinToString(" ").ifBlank { null }
        val name = p.str("name") ?: street ?: p.str("city") ?: return@mapNotNull null
        val detail = listOfNotNull(street, p.str("district"), p.str("city"), p.str("state"), p.str("country"))
            .filter { it != name }
            .distinct()
            .joinToString(", ")
            .ifBlank { null }
        PlaceDto(name, detail, round6(lat), round6(lon), p.str("osm_key"), p.str("osm_value"))
    }
}.getOrNull()

/** A Nominatim jsonv2 reverse answer; null for "Unable to geocode" or anything unreadable. */
internal fun parseNominatim(text: String): PlaceDto? = runCatching {
    val o = Json.parseToJsonElement(text).jsonObject
    val display = o.str("display_name") ?: return null
    val lat = o.str("lat")?.toDoubleOrNull() ?: return null
    val lon = o.str("lon")?.toDoubleOrNull() ?: return null
    val name = o.str("name") ?: display.substringBefore(',')
    PlaceDto(name, display.takeIf { it != name }, round6(lat), round6(lon), o.str("category"), o.str("type"))
}.getOrNull()

internal sealed interface OsrmParsed {
    data class Route(val result: RouteResult) : OsrmParsed

    data object NoRoute : OsrmParsed

    data object Invalid : OsrmParsed
}

/** An OSRM route answer: the first route, its geometry as [lat, lon] pairs, capped in size. */
internal fun parseOsrm(text: String): OsrmParsed = runCatching {
    val root = Json.parseToJsonElement(text).jsonObject
    when (root.str("code")) {
        "Ok" -> {
            val route = root["routes"]!!.jsonArray.first().jsonObject
            val coords = route["geometry"]!!.jsonObject["coordinates"]!!.jsonArray.map { pair ->
                val a = pair.jsonArray
                listOf(Coarse.round(a[1].jsonPrimitive.double, 5), Coarse.round(a[0].jsonPrimitive.double, 5))
            }
            OsrmParsed.Route(RouteResult(route["distance"]!!.jsonPrimitive.double, route["duration"]!!.jsonPrimitive.double, thin(coords, Providers.MAX_GEOMETRY_POINTS)))
        }
        "NoRoute", "NoSegment" -> OsrmParsed.NoRoute
        else -> OsrmParsed.Invalid
    }
}.getOrDefault(OsrmParsed.Invalid)

/** Every k-th point, always keeping the first and the last. */
internal fun <T> thin(points: List<T>, max: Int): List<T> {
    if (points.size <= max) return points
    val interior = points.size - 2
    val step = (interior + max - 3) / (max - 2)
    return listOf(points.first()) + points.subList(1, points.size - 1).filterIndexed { i, _ -> i % step == 0 } + points.last()
}
