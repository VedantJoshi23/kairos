package io.github.vedantjoshi23.kairos.feature.routing.api

import io.github.vedantjoshi23.kairos.core.kernel.LatLng

/**
 * The routing profile (DOM-ROUTING v1.2.0 §4). For [RAIL] every call answers on the device, a
 * straight line and the straight-line nearest-neighbour order, and sends no request (ADR-0014).
 * `app/` maps the trip's travel mode onto it; DOM-TRIP never sees this type (ARCH-SYSTEM §4).
 */
enum class RouteMode { WALK, CYCLE, DRIVE, RAIL }

/** Where an order or a multi-stop line came from: the device's straight line, or the gateway's road router (slice R1). */
enum class RouteSource {
    STRAIGHT_LINE,
    ROAD,
}

/**
 * Why an order is the straight-line one (DIV-010 owner-proxy ruling, 2026-12-11). The label
 * follows the cause; the visible text and the TalkBack text are the same.
 */
enum class StraightLineCause(val label: String) {
    /** Rail never asks a road router (ADR-0014). */
    RAIL("Straight-line order"),

    /** Walk, Cycle or Road with no network. */
    OFFLINE("Straight-line order (offline)"),

    /** Walk, Cycle or Road online, but the gateway throttled (429), failed (5xx, NoTrips) or timed out (slice R1). */
    ROAD_UNAVAILABLE("Straight-line order (road route unavailable)"),
}

/**
 * A suggested order of visit. [order] lists indexes into the stops that were passed in, each
 * once. [label] is shown with it, and [cause] says why a straight-line order was given (null
 * only for a road order, [RouteSource.ROAD]). A suggestion carries no ETA: it is never an alarm
 * promise (Law 2; DOM-ROUTING Invariant 1).
 */
data class OrderSuggestion(val order: List<Int>, val source: RouteSource, val label: String, val cause: StraightLineCause? = null)

/** One leg of a [MultiRoute]: road metres and the router's seconds from a road route; straight-line metres and no duration otherwise. */
data class RouteLeg(val distanceM: Double, val durationS: Double?)

/**
 * The line through the stops in the given order (DOM-ROUTING §4 `multiRoute`). [points] is the
 * origin, if there was one, then every stop, in order; [legs] joins consecutive points. [line]
 * is what the map draws: the road geometry for a [RouteSource.ROAD] route, else [points].
 * [attribution] names the router (R11). Display only: it never reaches an alarm (Law 2).
 */
data class MultiRoute(
    val points: List<LatLng>,
    val legs: List<RouteLeg>,
    val source: RouteSource,
    val label: String,
    val line: List<LatLng> = points,
    val attribution: String? = null,
) {
    val totalM: Double get() = legs.sumOf { it.distanceM }

    /** The total road estimate, only when every leg has one. */
    val totalS: Double? get() = legs.takeIf { l -> l.isNotEmpty() && l.all { it.durationS != null } }?.sumOf { it.durationS ?: 0.0 }
}

/** Why a road preview is not shown (FEAT-ROUTE-PREVIEW §3, §7). The visible text and the TalkBack text are the same. */
enum class PreviewUnavailable(val label: String) {
    /** No network: the preview is simply not offered (Law 9). */
    OFFLINE("Route preview unavailable offline"),

    /** The gateway throttled (429), its provider was busy or failing (503), or it timed out. */
    BUSY("Route preview unavailable right now"),

    /** The router found no road between the points (an island, a closed area). */
    NO_ROUTE("No road route"),
}

/**
 * A single-leg route preview (FEAT-ROUTE-PREVIEW §1, §3; DOM-ROUTING §4 `preview`). It is shown
 * and never feeds the alarm trigger (Law 2): the alarm stays on straight-line distance.
 */
sealed interface RoutePreview {
    val label: String

    /** The road line from the gateway: [points] in order, distance and the router's duration estimate. */
    data class Road(
        val points: List<LatLng>,
        val distanceM: Double,
        val durationS: Double,
        val mode: RouteMode,
        override val label: String,
        val attribution: String,
        val fixTheMapUrl: String?,
    ) : RoutePreview

    /** Rail: a straight line with its straight-line distance, no ETA, and no request (ADR-0014). */
    data class Straight(val points: List<LatLng>, val distanceM: Double, override val label: String) : RoutePreview

    data class Unavailable(val reason: PreviewUnavailable) : RoutePreview {
        override val label: String get() = reason.label
    }
}

/**
 * BC7 Routing (DOM-ROUTING v1.1.0 §4; ADR-0012). Nothing here feeds, delays or dismisses an
 * alarm: an order reaches the trip only when the user accepts it through `app/` (Invariant 1).
 * Every call returns; with no gateway, or offline, it answers by straight line (Invariant 2).
 */
interface RoutingApi {
    /**
     * The order to visit [stops] in, starting from [origin] (the user's last held position), or
     * from the first stop when there is no [origin]. [fixedLast], an index into [stops], stays last.
     */
    suspend fun suggestOrder(origin: LatLng?, stops: List<LatLng>, mode: RouteMode, fixedLast: Int? = null): OrderSuggestion

    /** The line from [origin], if any, through [orderedStops] in that order. */
    suspend fun multiRoute(origin: LatLng?, orderedStops: List<LatLng>, mode: RouteMode): MultiRoute

    /**
     * The road route from [from] to [to] for [mode] (FEAT-ROUTE-PREVIEW §4), sent only on a user
     * action, never polled. Rail answers on the device with a straight line; offline or on any
     * failure it is [RoutePreview.Unavailable]. It always returns.
     */
    suspend fun preview(from: LatLng, to: LatLng, mode: RouteMode): RoutePreview
}
