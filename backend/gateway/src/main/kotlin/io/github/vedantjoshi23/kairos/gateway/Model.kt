package io.github.vedantjoshi23.kairos.gateway

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/*
 * The gateway's JSON contract (STD-API rules 1, 2 and 4). Coordinates arrive in POST bodies
 * only; unknown fields are rejected (FEAT-PROVIDER-GATEWAY §3, Law 5), so a client can never
 * send a label, note or trip id along with a query.
 */

@Serializable
data class Point(val lat: Double, val lon: Double) {
    fun isValid(): Boolean = lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0
}

/** The commute mode as a search boost (ADR-0014 point 1): a category, never a coordinate (Law 5). */
@Serializable
enum class Boost { RAIL, ROAD, CYCLE, WALK, NONE }

@Serializable
data class SearchRequest(val q: String, val bias: Point? = null, val limit: Int = 8, val lang: String? = null, val boost: Boost = Boost.NONE)

@Serializable
data class ReverseRequest(val point: Point)

/** [profile] is foot, bike or car. */
@Serializable
data class RouteRequest(val from: Point, val to: Point, val profile: String)

/**
 * The multi-stop route (ADR-0012 point 1): [origin] (the user's position, absent with no fix),
 * 1 to 10 [stops], and the profile. [optimise] asks for the order of visit; [fixedLast] keeps
 * the last stop last. Coordinates and the mode only: no label, note or trip id (point 4).
 */
@Serializable
data class MultiRouteRequest(
    val origin: Point? = null,
    val stops: List<Point>,
    val profile: String,
    val optimise: Boolean = false,
    val fixedLast: Boolean = false,
)

/** One leg of a route: road metres and the router's seconds. */
@Serializable
data class LegDto(val distanceM: Double, val durationS: Double)

/**
 * [order] lists indexes into the request's stops in the order of visit (null unless optimised).
 * [legs] join the origin, if any, and the stops in that order; [geometry] is the whole line as
 * [lat, lon] pairs, with no closing leg back to the start.
 */
@Serializable
data class MultiRouteResponse(
    val profile: String,
    val order: List<Int>?,
    val legs: List<LegDto>,
    val distanceM: Double,
    val durationS: Double,
    val geometry: List<List<Double>>,
    val attribution: String,
    val attributionUrl: String,
    val fixTheMapUrl: String,
)

/** A place. [osmKey] and [osmValue] are the OSM tag, e.g. railway and station. */
@Serializable
data class PlaceDto(
    val name: String,
    val detail: String? = null,
    val lat: Double,
    val lon: Double,
    val osmKey: String? = null,
    val osmValue: String? = null,
)

/**
 * Every answer carries the provider's attribution for display (R11; DOM-GATEWAY Invariant 3).
 * The first [primaryCount] [results] are the unboosted query in provider order; the rest are the
 * boost query's extras (FEAT-PROVIDER-GATEWAY v1.2.1 §3). [boostApplied] is false when no boost
 * query ran: no boost, Walk, skipped, failed or timed out.
 */
@Serializable
data class SearchResponse(
    val results: List<PlaceDto>,
    val attribution: String,
    val attributionUrl: String,
    val primaryCount: Int = results.size,
    val boostApplied: Boolean = false,
)

@Serializable
data class ReverseResponse(val place: PlaceDto?, val attribution: String, val attributionUrl: String)

/** [geometry] is a list of [lat, lon] pairs. [fixTheMapUrl] is the FOSSGIS policy's "fix the map" link. */
@Serializable
data class RouteResponse(
    val profile: String,
    val distanceM: Double,
    val durationS: Double,
    val geometry: List<List<Double>>,
    val attribution: String,
    val attributionUrl: String,
    val fixTheMapUrl: String,
)

/** RFC 9457 problem details (STD-API rule 2): no stack traces, no internal ids, no echo of input. */
@Serializable
data class Problem(val type: String, val title: String, val status: Int, val detail: String? = null)

/** Strict: an unknown key is an error, never ignored. */
val GatewayJson = Json {
    ignoreUnknownKeys = false
    encodeDefaults = true
}

object Attribution {
    const val OSM_COPYRIGHT = "https://www.openstreetmap.org/copyright"
    const val FIX_THE_MAP = "https://www.openstreetmap.org/fixthemap"
    const val PHOTON = "Search by Photon (komoot) · © OpenStreetMap contributors, ODbL"
    const val NOMINATIM = "Nominatim · © OpenStreetMap contributors, ODbL"
    const val OSRM = "Route by OSRM (FOSSGIS) · © OpenStreetMap contributors, ODbL"
    const val VALHALLA = "Route by Valhalla (FOSSGIS) · © OpenStreetMap contributors, ODbL"
}
