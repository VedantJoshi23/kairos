package io.github.vedantjoshi23.kairos.feature.routing.domain

import io.github.vedantjoshi23.kairos.core.kernel.Geo
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.routing.api.MultiRoute
import io.github.vedantjoshi23.kairos.feature.routing.api.RouteLeg

/** The gateway's answer to one multi-stop request (DOM-GATEWAY `/v1/route/multi`; ADR-0012 point 1). */
sealed interface MultiRouteAnswer {
    /**
     * [order] indexes the stops that were sent, in the order of visit (null when not optimised);
     * [legs] join the origin, if any, and the stops in that order; [line] is the road geometry.
     */
    data class Ok(val order: List<Int>?, val legs: List<RouteLeg>, val line: List<LatLng>, val attribution: String) : MultiRouteAnswer

    /** 429 or 503 (throttled, busy, failing, or no road route); [retryAfterS] when the gateway gave one. */
    data class Busy(val retryAfterS: Long?) : MultiRouteAnswer

    /** No network. */
    data object Offline : MultiRouteAnswer

    /** A timeout, a refusal or an unreadable answer. */
    data object Failed : MultiRouteAnswer
}

/**
 * BC7's multi-stop way out to BC10, over HTTP only (ARCH-SYSTEM §4): coordinates and the
 * profile, nothing else (DOM-ROUTING Invariant 5). [fixedLast] keeps the last stop last.
 */
fun interface MultiRoutePort {
    suspend fun multi(origin: LatLng?, stops: List<LatLng>, profile: String, optimise: Boolean, fixedLast: Boolean): MultiRouteAnswer
}

/**
 * The client's own pace for multi-stop requests (ADR-0012 point 2): at most [perMinute] in any
 * 60 s (below the gateway's 6, so a burst of edits never meets its 429), and nothing until a
 * Retry-After has passed. A refused request falls back to the straight line; nothing is queued.
 */
class RequestBudget(private val perMinute: Int, private val nowMs: () -> Long) {
    private val sent = ArrayDeque<Long>()
    private var blockedUntilMs = 0L

    @Synchronized
    fun tryTake(): Boolean {
        val now = nowMs()
        while (sent.isNotEmpty() && now - sent.first() >= WINDOW_MS) sent.removeFirst()
        val open = now >= blockedUntilMs && sent.size < perMinute
        if (open) sent.addLast(now)
        return open
    }

    @Synchronized
    fun backOff(seconds: Long?) {
        val s = (seconds ?: DEFAULT_BACK_OFF_S).coerceIn(1, MAX_BACK_OFF_S)
        blockedUntilMs = maxOf(blockedUntilMs, nowMs() + s * 1_000)
    }

    companion object {
        const val WINDOW_MS = 60_000L
        const val DEFAULT_BACK_OFF_S = 30L
        const val MAX_BACK_OFF_S = 600L
    }
}

/**
 * Road lines already fetched, in memory only (Law 5: nothing is stored). A line matches the
 * same mode and stops, from an origin within [originToleranceM] (or both with none), for
 * [ttlMs]. So a recomposition, a small move or an order that `suggestOrder` already routed
 * never asks again.
 */
class RouteMemo(
    private val nowMs: () -> Long,
    private val ttlMs: Long = 10 * 60_000L,
    private val originToleranceM: Double = 150.0,
    private val maxEntries: Int = 16,
) {
    private data class Entry(val profile: String, val origin: LatLng?, val stops: List<LatLng>, val route: MultiRoute, val atMs: Long)

    private val entries = ArrayDeque<Entry>()

    @Synchronized
    fun get(profile: String, origin: LatLng?, stops: List<LatLng>): MultiRoute? {
        val now = nowMs()
        entries.removeAll { now - it.atMs > ttlMs }
        return entries.lastOrNull { it.profile == profile && it.stops == stops && near(it.origin, origin) }?.route
    }

    @Synchronized
    fun put(profile: String, origin: LatLng?, stops: List<LatLng>, route: MultiRoute) {
        entries.addLast(Entry(profile, origin, stops, route, nowMs()))
        while (entries.size > maxEntries) entries.removeFirst()
    }

    private fun near(a: LatLng?, b: LatLng?): Boolean =
        if (a == null || b == null) a == b else Geo.distanceMeters(a, b) <= originToleranceM
}
