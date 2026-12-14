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

data class RouteResult(val distanceM: Double, val durationS: Double, val geometry: List<List<Double>>, val legs: List<LegDto> = emptyList())

/**
 * The provider adapters (DOM-GATEWAY §2; ADR-0004): Photon for search and, first, reverse;
 * Nominatim as the reverse fallback, never for typeahead (KC-088); OSRM for routes, and its
 * `trip` service for the order of visit (ADR-0012).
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
    private val tripCache = TtlCache<String, List<Int>>(1_000, 10 * MINUTE, clock)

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
    suspend fun route(from: Point, to: Point, profile: String): Outcome<RouteResult> = routeVia(listOf(from, to), profile)

    /** The road route through [points] (2 or more, already coarsened) in the given order, with its legs. */
    suspend fun routeVia(points: List<Point>, profile: String): Outcome<RouteResult> {
        val key = (listOf(profile) + points.flatMap { listOf(it.lat, it.lon) }).joinToString("|")
        routeCache.get(key)?.let { return Outcome.Ok(it) }
        val url = config.osrmUrlTemplate.replace("{profile}", profile) + lonLats(points)
        val params = listOf("overview" to "simplified", "geometries" to "geojson", "alternatives" to "false", "steps" to "false")
        val text = when (val f = fetch(osrm, url, params)) {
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

    /**
     * The order of visit from OSRM `trip` (ADR-0012 point 1): indexes into [points] (already
     * coarsened), starting with 0, the source. With [fixedLast], the last point stays last
     * (`roundtrip=false&destination=last`); without, the trip is a round trip and the caller
     * drops the closing leg by never routing it (KC-196).
     */
    suspend fun trip(points: List<Point>, profile: String, fixedLast: Boolean): Outcome<List<Int>> {
        val key = (listOf(profile, fixedLast) + points.flatMap { listOf(it.lat, it.lon) }).joinToString("|")
        tripCache.get(key)?.let { return Outcome.Ok(it) }
        val url = config.osrmTripUrlTemplate.replace("{profile}", profile) + lonLats(points)
        val shape = if (fixedLast) listOf("roundtrip" to "false", "destination" to "last") else listOf("roundtrip" to "true")
        val params = listOf("source" to "first") + shape + listOf("overview" to "false", "steps" to "false")
        val text = when (val f = fetch(osrm, url, params)) {
            is Fetch.Body -> f.text
            is Fetch.Status -> if (f.code == 400) f.text else return Outcome.Unavailable
            else -> return f.asFailure()
        }
        return when (val parsed = parseOsrmTrip(text, points.size)) {
            is OsrmTripParsed.Order -> Outcome.Ok(parsed.order.also { tripCache.put(key, it) })
            OsrmTripParsed.NoTrip -> Outcome.NoRoute
            OsrmTripParsed.Invalid -> Outcome.Unavailable
        }
    }

    private fun lonLats(points: List<Point>) = points.joinToString(";") { "${it.lon.plain()},${it.lat.plain()}" }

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
            val legs = (route["legs"] as? JsonArray).orEmpty().map { leg ->
                val l = leg.jsonObject
                LegDto(l["distance"]!!.jsonPrimitive.double, l["duration"]!!.jsonPrimitive.double)
            }
            OsrmParsed.Route(RouteResult(route["distance"]!!.jsonPrimitive.double, route["duration"]!!.jsonPrimitive.double, thin(coords, Providers.MAX_GEOMETRY_POINTS), legs))
        }
        "NoRoute", "NoSegment" -> OsrmParsed.NoRoute
        else -> OsrmParsed.Invalid
    }
}.getOrDefault(OsrmParsed.Invalid)

internal sealed interface OsrmTripParsed {
    data class Order(val order: List<Int>) : OsrmTripParsed

    /** NoTrips, NoRoute or NoSegment, or the points split into more than one trip. */
    data object NoTrip : OsrmTripParsed

    data object Invalid : OsrmTripParsed
}

/**
 * An OSRM trip answer for [count] input points: the input indexes sorted by each waypoint's
 * `waypoint_index`. Every point must be in the one trip, and the order a permutation.
 */
internal fun parseOsrmTrip(text: String, count: Int): OsrmTripParsed = runCatching {
    val root = Json.parseToJsonElement(text).jsonObject
    when (root.str("code")) {
        "Ok" -> {
            val waypoints = root["waypoints"]!!.jsonArray.map { it.jsonObject }
            val split = waypoints.any { (it["trips_index"]?.jsonPrimitive?.doubleOrNull ?: 0.0) != 0.0 }
            val order = waypoints.withIndex().sortedBy { it.value["waypoint_index"]!!.jsonPrimitive.double }.map { it.index }
            when {
                split -> OsrmTripParsed.NoTrip
                waypoints.size != count || order.firstOrNull() != 0 -> OsrmTripParsed.Invalid
                else -> OsrmTripParsed.Order(order)
            }
        }
        "NoTrips", "NoRoute", "NoSegment" -> OsrmTripParsed.NoTrip
        else -> OsrmTripParsed.Invalid
    }
}.getOrDefault(OsrmTripParsed.Invalid)

/** Every k-th point, always keeping the first and the last. */
internal fun <T> thin(points: List<T>, max: Int): List<T> {
    if (points.size <= max) return points
    val interior = points.size - 2
    val step = (interior + max - 3) / (max - 2)
    return listOf(points.first()) + points.subList(1, points.size - 1).filterIndexed { i, _ -> i % step == 0 } + points.last()
}
