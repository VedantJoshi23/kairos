package io.github.vedantjoshi23.kairos.gateway

import io.ktor.client.engine.HttpClientEngine
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

/** An HTTP answer: status, JSON body, and Retry-After seconds for 429 and 503. */
data class Reply(val status: Int, val body: String, val retryAfterS: Long? = null) {
    val isProblem: Boolean get() = status >= 400
}

/** The POST endpoints and their per-client caps. */
enum class Endpoint(val path: String) {
    SEARCH("/v1/search"),
    REVERSE("/v1/reverse"),
    ROUTE("/v1/route"),
    ROUTE_MULTI("/v1/route/multi"),
    ROUTE_GUIDANCE("/v1/route/guidance"),
}

/** The request body could not be read as the endpoint's request. Its message is never shown or logged. */
class BadRequest(val detail: String) : Exception()

/**
 * BC10's endpoint logic (DOM-GATEWAY §4; FEAT-PROVIDER-GATEWAY §3), free of HTTP plumbing so
 * the rules are testable: validation, per-client caps, provider outcomes to RFC 9457 problems.
 * Coordinates are coarsened here, before any cache or provider sees them, and never logged.
 */
class Gateway(val config: GatewayConfig, engine: HttpClientEngine, clock: Clock = Clock.SYSTEM) {
    val metrics = Metrics()
    private val upstream = Upstream(engine, config.userAgent, config.providerTimeoutMs, metrics)
    val providers = Providers(config, upstream, clock)
    private val guides = GuidanceProviders(config, providers, clock, metrics)
    private val keys = ClientKeys()
    private val limiters = mapOf(
        Endpoint.SEARCH to ClientLimiter(config.limits.searchPerMinute, clock),
        Endpoint.REVERSE to ClientLimiter(config.limits.reversePerMinute, clock),
        Endpoint.ROUTE to ClientLimiter(config.limits.routePerMinute, clock),
        Endpoint.ROUTE_MULTI to ClientLimiter(config.limits.multiRoutePerMinute, clock),
        Endpoint.ROUTE_GUIDANCE to ClientLimiter(config.limits.guidancePerMinute, clock),
    )

    /** Guidance's second cap, per hour (ADR-0013 point 6). */
    private val guidanceHourly = ClientLimiter(config.limits.guidancePerHour, clock, windowMs = 3_600_000)

    /** Null if [clientAddress] may call [endpoint] now, else the 429 reply. */
    fun admit(endpoint: Endpoint, clientAddress: String): Reply? {
        val key = keys.of(clientAddress)
        val wait = limiters.getValue(endpoint).tryAcquire(key)
            ?: if (endpoint == Endpoint.ROUTE_GUIDANCE) guidanceHourly.tryAcquire(key) else null
        return wait?.let { problem(429, "rate-limited", "Too many requests", "Try again in $it s.", retryAfterS = it) }
    }

    suspend fun answer(endpoint: Endpoint, body: String): Reply = try {
        when (endpoint) {
            Endpoint.SEARCH -> search(decode<SearchRequest>(body))
            Endpoint.REVERSE -> reverse(decode<ReverseRequest>(body))
            Endpoint.ROUTE -> route(decode<RouteRequest>(body))
            Endpoint.ROUTE_MULTI -> multiRoute(decode<MultiRouteRequest>(body))
            Endpoint.ROUTE_GUIDANCE -> guidance(decode<GuidanceRequest>(body))
        }
    } catch (e: BadRequest) {
        problem(400, "invalid-request", "Invalid request", e.detail)
    }

    /**
     * The search (FEAT-PROVIDER-GATEWAY v1.2.1 §3). For Rail, Road and Cycle it adds the boost
     * query (ADR-0014 point 1), decided before the primary query takes its Photon slot and sent
     * after it, at the next slot; the two run together. The boost query never fails the search:
     * skipped, failed or past [GatewayConfig.boostTimeoutMs], the primary results go alone with
     * `boostApplied: false`. Extras that repeat a primary result are dropped.
     */
    private suspend fun search(r: SearchRequest): Reply {
        val q = r.q.trim()
        if (q.length !in MIN_QUERY..MAX_QUERY) throw BadRequest("q must be $MIN_QUERY to $MAX_QUERY characters.")
        if (r.limit !in 1..MAX_LIMIT) throw BadRequest("limit must be 1 to $MAX_LIMIT.")
        val bias = r.bias?.let { if (it.isValid()) Coarse.bias(it) else throw BadRequest("bias is not a valid point.") }
        val lang = r.lang?.lowercase()?.takeIf { it in PHOTON_LANGUAGES }
        val boosted = r.boost in Providers.BOOST_TAGS
        val allowed = boosted && providers.boostAllowed()
        return coroutineScope {
            val primary = async(start = CoroutineStart.UNDISPATCHED) { providers.search(q, bias, r.limit, lang) }
            val boost = if (!boosted) {
                null
            } else {
                async(start = CoroutineStart.UNDISPATCHED) {
                    withTimeoutOrNull(config.boostTimeoutMs) { providers.searchBoost(q, bias, lang, r.boost, allowed) } ?: BoostOutcome.Failed
                }
            }
            when (val o = primary.await()) {
                is Outcome.Ok -> {
                    val extra = boost?.await()
                    if (extra == BoostOutcome.Skipped) metrics.count("search_boost_skipped_total", Providers.PHOTON)
                    if (extra == BoostOutcome.Failed) metrics.count("search_boost_failed_total", Providers.PHOTON)
                    val fresh = nearbyExtras(o.value, (extra as? BoostOutcome.Applied)?.places.orEmpty().filter { e -> o.value.none { it.samePlace(e) } }, bias)
                    ok(SearchResponse(o.value + fresh, Attribution.PHOTON, Attribution.OSM_COPYRIGHT, o.value.size, extra is BoostOutcome.Applied))
                }
                else -> {
                    boost?.cancel()
                    failure(o)
                }
            }
        }
    }

    private fun PlaceDto.samePlace(o: PlaceDto) = name == o.name && osmKey == o.osmKey && osmValue == o.osmValue && lat == o.lat && lon == o.lon

    private suspend fun reverse(r: ReverseRequest): Reply {
        if (!r.point.isValid()) throw BadRequest("point is not a valid point.")
        val (o, attribution) = providers.reverse(Coarse.point(r.point))
        return when (o) {
            is Outcome.Ok -> ok(ReverseResponse(o.value, attribution, Attribution.OSM_COPYRIGHT))
            else -> failure(o)
        }
    }

    private suspend fun route(r: RouteRequest): Reply {
        if (!r.from.isValid() || !r.to.isValid()) throw BadRequest("from and to must be valid points.")
        if (r.profile !in PROFILES) throw BadRequest("profile must be foot, bike or car.")
        return when (val o = providers.route(Coarse.point(r.from), Coarse.point(r.to), r.profile)) {
            is Outcome.Ok -> ok(RouteResponse(r.profile, o.value.distanceM, o.value.durationS, o.value.geometry, Attribution.OSRM, Attribution.OSM_COPYRIGHT, Attribution.FIX_THE_MAP))
            else -> failure(o)
        }
    }

    /**
     * The multi-stop route (ADR-0012 point 1; FEAT-PROVIDER-GATEWAY v1.1.0 §3). Optimised: OSRM
     * `trip` for the order, then `route` through the stops in that order for the legs and the
     * line, so the round trip's closing leg is never drawn. Fixed order: `route` alone. Both are
     * cached by coarsened points and count against OSRM's 1 request/s. No route, as well as any
     * provider failure, is a 503 (point 1); the client falls back to the straight line.
     */
    private suspend fun multiRoute(r: MultiRouteRequest): Reply {
        if (r.stops.size !in 1..MAX_STOPS) throw BadRequest("stops must hold 1 to $MAX_STOPS points.")
        val points = listOfNotNull(r.origin) + r.stops
        if (points.size < 2) throw BadRequest("Send an origin and a stop, or two stops.")
        if (points.any { !it.isValid() }) throw BadRequest("Every point must be a valid point.")
        if (r.profile !in PROFILES) throw BadRequest("profile must be foot, bike or car.")
        val coarse = points.map(Coarse::point)
        val head = if (r.origin != null) 1 else 0
        val free = r.stops.size - (if (head == 0) 1 else 0) - (if (r.fixedLast) 1 else 0)
        val order: List<Int>? = when {
            !r.optimise -> null
            free <= 1 -> r.stops.indices.toList()
            else -> when (val o = providers.trip(coarse, r.profile, r.fixedLast)) {
                // The trip's order over every point, origin first: as indexes into the stops.
                is Outcome.Ok -> o.value.drop(head).map { it - head }
                else -> return multiFailure(o)
            }
        }
        val visit = coarse.take(head) + (order ?: r.stops.indices.toList()).map { coarse[it + head] }
        return when (val o = providers.routeVia(visit, r.profile)) {
            is Outcome.Ok -> {
                val v = o.value
                val legs = v.legs.takeIf { it.size == visit.size - 1 } ?: return multiFailure(Outcome.Unavailable)
                ok(MultiRouteResponse(r.profile, order, legs, v.distanceM, v.durationS, v.geometry, Attribution.OSRM, Attribution.OSM_COPYRIGHT, Attribution.FIX_THE_MAP))
            }
            else -> multiFailure(o)
        }
    }

    /**
     * Turn-by-turn guidance (ADR-0013 point 5; FEAT-PROVIDER-GATEWAY v1.2.1 §3): the origin and
     * the remaining stops in order, one leg each, from the configured provider (or its fallback),
     * normalised into the SDK's route schema. Display and voice only: nothing here reaches an
     * alarm (Law 2). There is no guidance on Rail, so rail is refused with the other unknown
     * profiles. No route is a 422, as for the single route.
     */
    private suspend fun guidance(r: GuidanceRequest): Reply {
        if (r.stops.size !in 1..MAX_STOPS) throw BadRequest("stops must hold 1 to $MAX_STOPS points.")
        val points = listOf(r.origin) + r.stops
        if (points.any { !it.isValid() }) throw BadRequest("Every point must be a valid point.")
        if (r.profile !in PROFILES) throw BadRequest("profile must be foot, bike or car; there is no guidance on Rail.")
        val (provider, o) = guides.guide(points.map(Coarse::point), r.profile)
        return when (o) {
            is Outcome.Ok -> {
                val attribution = if (provider == Providers.VALHALLA) Attribution.VALHALLA else Attribution.OSRM
                Reply(200, GuidanceJson.encodeToString(GuidanceResponse(r.profile, provider, o.value, attribution, Attribution.OSM_COPYRIGHT, Attribution.FIX_THE_MAP)))
            }
            else -> failure(o)
        }
    }

    private fun multiFailure(o: Outcome<*>): Reply =
        if (o == Outcome.NoRoute) problem(503, "no-route", "No road route", "The provider found no road route through these points.") else failure(o)

    private fun failure(o: Outcome<*>): Reply = when (o) {
        Outcome.Busy -> problem(503, "provider-busy", "The provider is busy", "Try again shortly.", retryAfterS = BUSY_RETRY_S)
        Outcome.NoRoute -> problem(422, "no-route", "No route", "The provider found no route between these points.")
        else -> problem(503, "provider-unavailable", "The provider is unavailable", "Try again later.", retryAfterS = UNAVAILABLE_RETRY_S)
    }

    private inline fun <reified T> ok(value: T) = Reply(200, GatewayJson.encodeToString(value))

    private inline fun <reified T> decode(body: String): T = try {
        GatewayJson.decodeFromString<T>(body)
    } catch (e: SerializationException) {
        throw BadRequest("The body is not a valid request for this endpoint.")
    } catch (e: IllegalArgumentException) {
        throw BadRequest("The body is not a valid request for this endpoint.")
    }

    fun close() = upstream.close()

    companion object {
        const val MIN_QUERY = 3
        const val MAX_QUERY = 200
        const val MAX_LIMIT = 10
        const val MAX_STOPS = 10
        const val MAX_BODY_BYTES = 4_096L
        const val BUSY_RETRY_S = 5L
        const val UNAVAILABLE_RETRY_S = 10L
        val PROFILES = setOf("foot", "bike", "car")

        /** The languages photon.komoot.io serves; anything else uses its default. */
        val PHOTON_LANGUAGES = setOf("default", "en", "de", "fr")

        fun problem(status: Int, type: String, title: String, detail: String? = null, retryAfterS: Long? = null) =
            Reply(status, GatewayJson.encodeToString(Problem("https://github.com/VedantJoshi23/kairos/problems/$type", title, status, detail)), retryAfterS)
    }
}
