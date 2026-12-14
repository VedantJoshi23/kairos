package io.github.vedantjoshi23.kairos.gateway

import io.ktor.client.engine.HttpClientEngine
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
    private val keys = ClientKeys()
    private val limiters = mapOf(
        Endpoint.SEARCH to ClientLimiter(config.limits.searchPerMinute, clock),
        Endpoint.REVERSE to ClientLimiter(config.limits.reversePerMinute, clock),
        Endpoint.ROUTE to ClientLimiter(config.limits.routePerMinute, clock),
    )

    /** Null if [clientAddress] may call [endpoint] now, else the 429 reply. */
    fun admit(endpoint: Endpoint, clientAddress: String): Reply? = limiters.getValue(endpoint).tryAcquire(keys.of(clientAddress))?.let { wait ->
        problem(429, "rate-limited", "Too many requests", "Try again in $wait s.", retryAfterS = wait)
    }

    suspend fun answer(endpoint: Endpoint, body: String): Reply = try {
        when (endpoint) {
            Endpoint.SEARCH -> search(decode<SearchRequest>(body))
            Endpoint.REVERSE -> reverse(decode<ReverseRequest>(body))
            Endpoint.ROUTE -> route(decode<RouteRequest>(body))
        }
    } catch (e: BadRequest) {
        problem(400, "invalid-request", "Invalid request", e.detail)
    }

    private suspend fun search(r: SearchRequest): Reply {
        val q = r.q.trim()
        if (q.length !in MIN_QUERY..MAX_QUERY) throw BadRequest("q must be $MIN_QUERY to $MAX_QUERY characters.")
        if (r.limit !in 1..MAX_LIMIT) throw BadRequest("limit must be 1 to $MAX_LIMIT.")
        val bias = r.bias?.let { if (it.isValid()) Coarse.bias(it) else throw BadRequest("bias is not a valid point.") }
        val lang = r.lang?.lowercase()?.takeIf { it in PHOTON_LANGUAGES }
        return when (val o = providers.search(q, bias, r.limit, lang)) {
            is Outcome.Ok -> ok(SearchResponse(o.value, Attribution.PHOTON, Attribution.OSM_COPYRIGHT))
            else -> failure(o)
        }
    }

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
