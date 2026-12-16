package io.github.vedantjoshi23.kairos.feature.routing.domain

import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.routing.api.MultiRoute
import io.github.vedantjoshi23.kairos.feature.routing.api.OrderSuggestion
import io.github.vedantjoshi23.kairos.feature.routing.api.PreviewUnavailable
import io.github.vedantjoshi23.kairos.feature.routing.api.RouteMode
import io.github.vedantjoshi23.kairos.feature.routing.api.RoutePreview
import io.github.vedantjoshi23.kairos.feature.routing.api.RouteSource
import io.github.vedantjoshi23.kairos.feature.routing.api.RoutingApi
import io.github.vedantjoshi23.kairos.feature.routing.api.StraightLineCause

/** The gateway's answer to one single-leg route request (DOM-GATEWAY `/v1/route`). */
sealed interface RouteAnswer {
    data class Ok(val points: List<LatLng>, val distanceM: Double, val durationS: Double, val attribution: String, val fixTheMapUrl: String?) : RouteAnswer

    /** 429 or 503: throttled, or the provider is busy or failing. */
    data object Busy : RouteAnswer

    /** No network. */
    data object Offline : RouteAnswer

    /** The router found no route. */
    data object NoRoute : RouteAnswer

    /** A timeout, a refusal or an unreadable answer. */
    data object Failed : RouteAnswer
}

/** BC7's way out to BC10, over HTTP only (ARCH-SYSTEM §4). [profile] is foot, bike or car. */
fun interface RoutePort {
    suspend fun route(from: LatLng, to: LatLng, profile: String): RouteAnswer
}

/**
 * [RoutingApi] with the gateway (slice 3; slice R1; FEAT-ROUTE-PREVIEW v1.1.0 and v1.2.0).
 * [preview] asks `/v1/route`; [suggestOrder] and [multiRoute] ask `/v1/route/multi` through
 * [multiPort] for Walk, Cycle and Road, and answer Rail on the device (ADR-0014). Every call
 * returns: offline, throttled, failing, over the client's own pace, or before the user has seen
 * the v1.1.0 disclosure ([roadAllowed]), it is the straight line, labelled by cause (DIV-010
 * ruling; DOM-ROUTING Invariant 2). Road lines are kept in memory ([RouteMemo]) so a redraw
 * never asks twice. Nothing here touches an alarm (Law 2; Invariant 1).
 */
class GatewayRouting(
    private val port: RoutePort,
    private val multiPort: MultiRoutePort? = null,
    private val roadAllowed: () -> Boolean = { true },
    nowMs: () -> Long = System::currentTimeMillis,
    private val offline: OfflineRouting = OfflineRouting(),
) : RoutingApi by offline {
    private val budget = RequestBudget(CLIENT_PER_MINUTE, nowMs)
    private val memo = RouteMemo(nowMs)

    override suspend fun preview(from: LatLng, to: LatLng, mode: RouteMode): RoutePreview {
        val profile = profileOf(mode) ?: return OfflineRouting.railPreview(from, to)
        return when (val answer = port.route(from, to, profile)) {
            is RouteAnswer.Ok -> RoutePreview.Road(answer.points, answer.distanceM, answer.durationS, mode, roadLabel(mode), answer.attribution, answer.fixTheMapUrl)
            RouteAnswer.Offline -> RoutePreview.Unavailable(PreviewUnavailable.OFFLINE)
            RouteAnswer.NoRoute -> RoutePreview.Unavailable(PreviewUnavailable.NO_ROUTE)
            RouteAnswer.Busy, RouteAnswer.Failed -> RoutePreview.Unavailable(PreviewUnavailable.BUSY)
        }
    }

    override suspend fun suggestOrder(origin: LatLng?, stops: List<LatLng>, mode: RouteMode, fixedLast: Int?): OrderSuggestion {
        val profile = profileOf(mode)
        val last = fixedLast?.takeIf { stops.size > 1 && it in stops.indices }
        // The fixed stop is sent last; the answer's indexes are mapped back to the caller's.
        val sent = stops.indices.filter { it != last } + listOfNotNull(last)
        val answer = if (profile == null || stops.size < 2) null else ask(origin, sent.map { stops[it] }, profile, optimise = true, fixedLast = last != null)
        val ok = answer as? MultiRouteAnswer.Ok
        val order = ok?.order?.takeIf { it.sorted() == sent.indices.toList() }
        if (profile == null || ok == null || order == null) {
            return StraightLineOrder.suggestion(origin, stops, causeOf(mode, answer), fixedLast)
        }
        val suggested = order.map { sent[it] }
        // The road line for the suggested order comes with it: drawing that order asks nothing more.
        remember(profile, origin, suggested.map { stops[it] }, ok, mode)
        return if (shorterThanCurrent(profile, origin, stops, suggested, ok, last)) {
            OrderSuggestion(suggested, RouteSource.ROAD, ROAD_ORDER_LABEL, cause = null)
        } else {
            OrderSuggestion(stops.indices.toList(), RouteSource.ROAD, KEPT_ORDER_LABEL, cause = null)
        }
    }

    /**
     * A suggestion never lengthens the path (DIV-028): it stands only when it is shorter than the caller's own
     * order, by road when that line is known (the plan draws it), else in a straight line. A fixed last stop that
     * is not already last has no order to keep, so the suggestion stands.
     */
    private fun shorterThanCurrent(profile: String, origin: LatLng?, stops: List<LatLng>, suggested: List<Int>, ok: MultiRouteAnswer.Ok, last: Int?): Boolean {
        val current = stops.indices.toList()
        if (suggested == current || (last != null && last != stops.lastIndex)) return true
        val currentRoadM = memo.get(profile, origin, stops)?.legs?.sumOf { it.distanceM }
        return when {
            currentRoadM != null -> ok.legs.sumOf { it.distanceM } < currentRoadM
            else -> StraightLineOrder.pathLengthM(origin, suggested.map { stops[it] }) < StraightLineOrder.pathLengthM(origin, stops)
        }
    }

    override suspend fun multiRoute(origin: LatLng?, orderedStops: List<LatLng>, mode: RouteMode): MultiRoute {
        val profile = profileOf(mode)
        val drawable = orderedStops.size + (if (origin == null) 0 else 1) >= 2
        if (profile == null || !drawable) return offline.multiRoute(origin, orderedStops, mode)
        return memo.get(profile, origin, orderedStops) ?: fetchLine(profile, origin, orderedStops, mode)
    }

    private suspend fun fetchLine(profile: String, origin: LatLng?, orderedStops: List<LatLng>, mode: RouteMode): MultiRoute {
        val answer = ask(origin, orderedStops, profile, optimise = false, fixedLast = false)
        val road = (answer as? MultiRouteAnswer.Ok)?.let { remember(profile, origin, orderedStops, it, mode) }
        val label = if (causeOf(mode, answer) == StraightLineCause.OFFLINE) OfflineRouting.LINE_LABEL else UNAVAILABLE_LINE_LABEL
        return road ?: StraightLinePath.route(origin, orderedStops, label)
    }

    /** One request, if the disclosure, the port and the client's pace allow it; null means not sent. */
    private suspend fun ask(origin: LatLng?, stops: List<LatLng>, profile: String, optimise: Boolean, fixedLast: Boolean): MultiRouteAnswer? {
        val p = multiPort?.takeIf { roadAllowed() && budget.tryTake() } ?: return null
        return p.multi(origin, stops, profile, optimise, fixedLast).also { if (it is MultiRouteAnswer.Busy) budget.backOff(it.retryAfterS) }
    }

    /** The road line for [ordered], kept for later draws; null if the answer doesn't fit the stops. */
    private fun remember(profile: String, origin: LatLng?, ordered: List<LatLng>, answer: MultiRouteAnswer.Ok, mode: RouteMode): MultiRoute? {
        val points = listOfNotNull(origin) + ordered
        if (answer.legs.size != points.size - 1 || answer.line.size < 2) return null
        return MultiRoute(points, answer.legs, RouteSource.ROAD, roadLabel(mode), answer.line, answer.attribution).also { memo.put(profile, origin, ordered, it) }
    }

    /** DIV-010 ruling: Rail; offline when the network is down or no gateway is wired; otherwise the road route was unavailable. */
    private fun causeOf(mode: RouteMode, answer: MultiRouteAnswer?): StraightLineCause = when {
        mode == RouteMode.RAIL -> StraightLineCause.RAIL
        answer == MultiRouteAnswer.Offline || multiPort == null -> StraightLineCause.OFFLINE
        else -> StraightLineCause.ROAD_UNAVAILABLE
    }

    companion object {
        /** The client's own cap on multi-stop requests, below the gateway's 6 a minute (ADR-0012 point 2). */
        const val CLIENT_PER_MINUTE = 5

        /** A road order (FEAT-ROUTE-PREVIEW v1.1.0 §3): a suggestion, never an alarm promise. */
        const val ROAD_ORDER_LABEL = "Suggested order by road"

        /** The suggestion was no shorter than the user's own order, so that order stays (DIV-028). */
        const val KEPT_ORDER_LABEL = "Your order is already the shortest by road"

        /** The straight line when the road router was asked and could not answer (DIV-010 ruling). */
        const val UNAVAILABLE_LINE_LABEL = "Straight line (road route unavailable)"

        /** FEAT-ROUTE-PREVIEW v1.2.0 §3: foot, bike or car; Rail sends no request (null). */
        fun profileOf(mode: RouteMode): String? = when (mode) {
            RouteMode.WALK -> "foot"
            RouteMode.CYCLE -> "bike"
            RouteMode.DRIVE -> "car"
            RouteMode.RAIL -> null
        }

        /** The ETA is a road estimate, never an alarm promise (Law 2); Road says it is a car estimate. */
        fun roadLabel(mode: RouteMode): String = when (mode) {
            RouteMode.WALK -> "Walking route (estimate)"
            RouteMode.CYCLE -> "Cycling route (estimate)"
            RouteMode.DRIVE, RouteMode.RAIL -> "By road (car estimate)"
        }
    }
}
