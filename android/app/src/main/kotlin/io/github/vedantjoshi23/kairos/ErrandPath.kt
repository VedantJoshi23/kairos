package io.github.vedantjoshi23.kairos

import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.map.platform.Overlay
import io.github.vedantjoshi23.kairos.feature.routing.api.MultiRoute
import io.github.vedantjoshi23.kairos.feature.routing.api.RouteMode
import io.github.vedantjoshi23.kairos.feature.routing.api.RoutingApi
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopState
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService
import io.github.vedantjoshi23.kairos.feature.trip.ui.PathLegView
import io.github.vedantjoshi23.kairos.feature.trip.ui.PathView
import io.github.vedantjoshi23.kairos.feature.trip.ui.StopDraft

/*
 * The errand order and path in the composition root (slice E5; FEAT-ERRAND-TRIP §2 "via app/";
 * ADR-0012 point 3). BC7 answers with stop positions only; the trip gets the result as a reorder
 * the user asked for, and the map gets it as overlays. DOM-TRIP never depends on DOM-ROUTING.
 */

/** The plan's stops in the planned order. */
fun planPathStops(plan: List<StopDraft>): List<PathStop> = plan.mapIndexed { i, s -> PathStop(s.id, s.displayName(i + 1), LatLng(s.lat, s.lon)) }

/** A running errand's stops still to visit (pending or arrived), in order: a stop marked done leaves the path. */
fun tripPathStops(t: TripService.Companion.Status): List<PathStop> =
    t.stops.filter { it.state == StopState.PENDING || it.state == StopState.ARRIVED }.map { PathStop(it.id, it.name, LatLng(it.lat, it.lon)) }

/** The routing profile for the trip's mode (FEAT-COMMUTE-MODE; DOM-ROUTING v1.2.0): the mapping lives in app/. */
fun TravelMode.routeMode(): RouteMode = when (this) {
    TravelMode.WALK -> RouteMode.WALK
    TravelMode.CYCLE -> RouteMode.CYCLE
    TravelMode.ROAD -> RouteMode.DRIVE
    TravelMode.RAIL -> RouteMode.RAIL
}

/**
 * The errand path (slice E5; ADR-0012 point 3): from "You" when a fix is held, through [stops]
 * in order. Recomputed when the fix, the stops or the mode change; it never moves the camera.
 */
@Composable
fun rememberErrandPath(routing: RoutingApi, me: LatLng?, stops: List<PathStop>, mode: RouteMode): MultiRoute? =
    produceState<MultiRoute?>(null, routing, me, stops, mode) {
        value = if (stops.isEmpty()) null else routing.multiRoute(me, stops.map { it.position }, mode)
    }.value

/** The path for the sheets: legs named "You" and by stop; null until the line matches [stops]. */
fun pathView(route: MultiRoute?, hasOrigin: Boolean, stops: List<PathStop>): PathView? {
    val names = listOfNotNull("You".takeIf { hasOrigin }) + stops.map { it.name }
    if (route == null || route.points.size != names.size) return null
    return PathView(route.label, route.legs.mapIndexed { i, leg -> PathLegView(names[i], names[i + 1], leg.distanceM) })
}

/** The line on the map: its points as PATH overlays, in the planned order (DOM-MAP v1.1.0 §4). */
fun pathOverlays(route: MultiRoute?): List<Overlay> =
    route?.points.orEmpty().mapIndexed { i, p -> Overlay("path-$i", Overlay.Kind.PATH, p.lat, p.lon, "") }

/** "Suggest order" in the plan (FEAT-ERRAND-TRIP §3): from the held fix, or the first stop with none. */
suspend fun suggestPlanOrder(state: ErrandUiState, routing: RoutingApi, me: LatLng?, mode: RouteMode) {
    val stops = planPathStops(state.plan)
    if (stops.size < 2) return
    val s = routing.suggestOrder(me, stops.map { it.position }, mode)
    state.applyPlanOrder(s.order, s.label)
}

/**
 * Where a mid-trip order starts (DIV-010 owner-proxy ruling, 2026-12-11): the last held trip
 * fix; with none, the most recently done stop; with neither, null, so the first remaining stop
 * in the current order starts.
 */
fun tripOrderOrigin(t: TripService.Companion.Status, me: LatLng?): LatLng? =
    me ?: t.stops.filter { it.state == StopState.DONE }.maxByOrNull { it.doneAtElapsedMs ?: Long.MIN_VALUE }?.let { LatLng(it.lat, it.lon) }

/**
 * "Suggest order" during a trip (DIV-010 ruling): only pending and arrived stops are reordered,
 * from [tripOrderOrigin]; done stops stay at the front in their relative order; removed stops
 * aren't listed. The result goes to the trip only as a reorder (DOM-ROUTING Invariant 1),
 * never into alarm evaluation (Law 2).
 */
suspend fun suggestTripOrder(t: TripService.Companion.Status, routing: RoutingApi, me: LatLng?): Pair<List<String>, AppliedOrder>? {
    val open = tripPathStops(t)
    if (open.size < 2) return null
    val s = routing.suggestOrder(tripOrderOrigin(t, me), open.map { it.position }, t.mode.routeMode())
    val ordered = s.order.map { open[it].id }
    val done = t.stops.filter { it.state == StopState.DONE }.map { it.id }
    return (done + ordered) to AppliedOrder(ordered, s.label)
}
