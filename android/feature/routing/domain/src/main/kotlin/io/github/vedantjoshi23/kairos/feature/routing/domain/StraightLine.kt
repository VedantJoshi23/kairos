package io.github.vedantjoshi23.kairos.feature.routing.domain

import io.github.vedantjoshi23.kairos.core.kernel.Geo
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.routing.api.MultiRoute
import io.github.vedantjoshi23.kairos.feature.routing.api.OrderSuggestion
import io.github.vedantjoshi23.kairos.feature.routing.api.PreviewUnavailable
import io.github.vedantjoshi23.kairos.feature.routing.api.RouteLeg
import io.github.vedantjoshi23.kairos.feature.routing.api.RouteMode
import io.github.vedantjoshi23.kairos.feature.routing.api.RoutePreview
import io.github.vedantjoshi23.kairos.feature.routing.api.RouteSource
import io.github.vedantjoshi23.kairos.feature.routing.api.RoutingApi
import io.github.vedantjoshi23.kairos.feature.routing.api.StraightLineCause

/**
 * The on-device order of visit (ADR-0012 point 3; DOM-ROUTING Invariant 2): nearest neighbour
 * on straight-line distance, starting from the origin. The spec names nearest neighbour and no
 * improvement pass, so there is none; the order is a suggestion the user can change.
 */
object StraightLineOrder {
    /**
     * Indexes into [stops] in the order of visit. From [origin] when there is one; otherwise the
     * first stop starts the order (or, if it is [fixedLast], the next one). At each step the
     * nearest unvisited stop comes next; on an exact tie, the one listed first wins, so the same
     * input always gives the same order. [fixedLast], when it is a valid index of two or more
     * stops, stays last. Any size is ordered; the trip caps stops at 10 (FEAT-ERRAND-TRIP §3).
     */
    fun order(origin: LatLng?, stops: List<LatLng>, fixedLast: Int? = null): List<Int> {
        val last = fixedLast?.takeIf { stops.size > 1 && it in stops.indices }
        val left = stops.indices.filterTo(mutableListOf()) { it != last }
        val out = mutableListOf<Int>()
        var at = origin
        while (left.isNotEmpty()) {
            val from = at
            val next = if (from == null) left.first() else left.minBy { Geo.distanceMeters(from, stops[it]) }
            left.remove(next)
            out += next
            at = stops[next]
        }
        if (last != null) out += last
        return out
    }

    /**
     * The straight-line suggestion for [cause], labelled by it (DIV-010 ruling). R1's fallback calls this with
     * ROAD_UNAVAILABLE. A suggestion never lengthens the path (DIV-028): when nearest neighbour is no shorter
     * than the order the caller already has, that order stays and the label says so.
     */
    fun suggestion(origin: LatLng?, stops: List<LatLng>, cause: StraightLineCause, fixedLast: Int? = null): OrderSuggestion {
        val suggested = order(origin, stops, fixedLast)
        val current = stops.indices.toList()
        val keepable = fixedLast == null || fixedLast == stops.lastIndex || stops.size < 2
        if (keepable && suggested != current && pathLengthM(origin, suggested.map { stops[it] }) >= pathLengthM(origin, stops)) {
            return OrderSuggestion(current, RouteSource.STRAIGHT_LINE, "${cause.label}: $KEPT_SUFFIX", cause)
        }
        return OrderSuggestion(suggested, RouteSource.STRAIGHT_LINE, cause.label, cause)
    }

    /** The open path's straight-line length: the origin, if any, then each stop in turn. */
    fun pathLengthM(origin: LatLng?, ordered: List<LatLng>): Double =
        (listOfNotNull(origin) + ordered).zipWithNext { a, b -> Geo.distanceMeters(a, b) }.sum()

    /** Appended to a label when the user's own order is already as short as the suggestion (DIV-028). */
    const val KEPT_SUFFIX = "your order is already the shortest"

    /** The cause with no gateway answer: Rail always, otherwise no network (DIV-010 ruling). */
    fun causeWithoutGateway(mode: RouteMode): StraightLineCause =
        if (mode == RouteMode.RAIL) StraightLineCause.RAIL else StraightLineCause.OFFLINE
}

/** Straight segments through points in order, each with its straight-line distance and no ETA. */
object StraightLinePath {
    fun route(origin: LatLng?, orderedStops: List<LatLng>, label: String): MultiRoute {
        val points = listOfNotNull(origin) + orderedStops
        val legs = points.zipWithNext { a, b -> RouteLeg(Geo.distanceMeters(a, b), durationS = null) }
        return MultiRoute(points, legs, RouteSource.STRAIGHT_LINE, label)
    }
}

/**
 * [RoutingApi] with no network (slice E5; Law 9): every mode gets the straight-line answer, and
 * Rail always does (DOM-ROUTING v1.2.0 §4). [GatewayRouting] falls back to it. Nothing is
 * queued for later (FEAT-ERRAND-TRIP §7).
 */
class OfflineRouting : RoutingApi {
    override suspend fun suggestOrder(origin: LatLng?, stops: List<LatLng>, mode: RouteMode, fixedLast: Int?): OrderSuggestion =
        StraightLineOrder.suggestion(origin, stops, StraightLineOrder.causeWithoutGateway(mode), fixedLast)

    override suspend fun multiRoute(origin: LatLng?, orderedStops: List<LatLng>, mode: RouteMode): MultiRoute =
        StraightLinePath.route(origin, orderedStops, if (mode == RouteMode.RAIL) RAIL_LINE_LABEL else LINE_LABEL)

    /** Rail: the straight line (ADR-0014). Any other mode: no road preview without the gateway (Law 9). */
    override suspend fun preview(from: LatLng, to: LatLng, mode: RouteMode): RoutePreview =
        if (mode == RouteMode.RAIL) railPreview(from, to) else RoutePreview.Unavailable(PreviewUnavailable.OFFLINE)

    companion object {
        /** The line's label off the road router: straight segments, straight-line distances, no ETA (ADR-0012 point 3). */
        const val LINE_LABEL = "Straight line (offline)"

        /** FEAT-ROUTE-PREVIEW v1.2.0 §3: Rail draws a straight line with no request. */
        const val RAIL_LINE_LABEL = "Rail: straight line (no rail routing)"

        fun railPreview(from: LatLng, to: LatLng): RoutePreview.Straight =
            RoutePreview.Straight(listOf(from, to), Geo.distanceMeters(from, to), RAIL_LINE_LABEL)
    }
}
