package io.github.vedantjoshi23.kairos

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.vedantjoshi23.kairos.core.kernel.Geo
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.location.api.ConsentApi
import io.github.vedantjoshi23.kairos.feature.location.api.ConsentKind
import io.github.vedantjoshi23.kairos.feature.location.api.DisclosureVersion
import io.github.vedantjoshi23.kairos.feature.location.ui.DisclosureScreen
import io.github.vedantjoshi23.kairos.feature.routing.api.MultiRoute
import io.github.vedantjoshi23.kairos.feature.routing.api.RouteMode
import io.github.vedantjoshi23.kairos.feature.routing.api.RoutingApi
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/*
 * The road line in the composition root (slice R1; ADR-0012; FEAT-ROUTE-PREVIEW v1.1.0 §3).
 * During a trip, single-destination or errand, and in the errand plan, the line runs from "You"
 * through the stops still to visit, along the roads in Walk, Cycle and Road, and straight in
 * Rail or when the road router can't answer. It is display only: alarms stay on straight-line
 * distance and never wait for it (Law 2; DOM-ROUTING Invariant 1).
 */

/**
 * Whether the v1.1.0 disclosure, which names route and order requests, is in force
 * (FEAT-LOCATION-CONSENT v1.1.0 §3). Routing reads it before every multi-stop request; until
 * it is true, every line and order is the straight one and nothing is sent.
 */
@Singleton
class RouteDisclosureGate @Inject constructor() {
    @Volatile var allowed: Boolean = false
}

/** The stops a running trip's line goes through: an errand's stops still to visit, or the one destination. */
fun activeTripPathStops(t: TripService.Companion.Status): List<PathStop> =
    if (t.errand) tripPathStops(t) else listOf(PathStop("destination", t.label, LatLng(t.lat, t.lon)))

/**
 * True when drawing these stops would ask the road router (Walk, Cycle or Road, with at least
 * two points), so the v1.1.0 disclosure must come first.
 */
fun wantsRoadRoute(stops: List<PathStop>, mode: RouteMode, hasFix: Boolean): Boolean =
    mode != RouteMode.RAIL && stops.isNotEmpty() && stops.size + (if (hasFix) 1 else 0) >= 2

/**
 * Where a road line starts (ADR-0012 point 2: a route request goes out on a user action or a
 * stop edit, never polled). The origin is the fix held when the stops, their order, the mode
 * or the consent last changed, or the first fix after that. A walk along the line asks nothing,
 * but with no trip running, once the fix is more than [REANCHOR_M] from the held origin (the same
 * tolerance as `RouteMemo`) the origin moves to it, so the line starts at "You" again (bug 7). During
 * a trip (`reanchor = false`) the origin is held: re-anchoring would send the live position to the
 * gateway about every 150 m, which is polling (ADR-0012 point 2, DIV-028 R1). A straight line (Rail, or no consent) has no
 * request to save and follows the fix.
 */
class PathOrigin {
    private var held: LatLng? = null

    fun of(me: LatLng?, followsFix: Boolean, reanchor: Boolean = true): LatLng? {
        if (followsFix) return me
        val h = held
        if (h == null || (reanchor && movedFar(h, me))) held = me ?: h
        return held
    }

    private fun movedFar(from: LatLng, to: LatLng?): Boolean = to != null && Geo.distanceMeters(from, to) > REANCHOR_M

    companion object {
        /** How far the fix may drift from the held origin before the line is drawn from "You" again. */
        const val REANCHOR_M = 150.0
    }
}

/**
 * The line through [stops] in order (slice R1). Asked again only when the stops, the order, the
 * mode, the consent or the held origin change; the last line stays drawn until the new one is
 * in, and [RoutingApi] answers repeats from memory.
 */
@Composable
fun rememberErrandPath(routing: RoutingApi, me: LatLng?, stops: List<PathStop>, mode: RouteMode, roadAllowed: Boolean, tripActive: Boolean = false): MultiRoute? {
    val anchor = remember(stops, mode, roadAllowed) { PathOrigin() }
    val origin = anchor.of(me, followsFix = mode == RouteMode.RAIL || !roadAllowed, reanchor = !tripActive)
    var route by remember { mutableStateOf<MultiRoute?>(null) }
    LaunchedEffect(routing, origin, stops, mode, roadAllowed) {
        route = if (stops.isEmpty()) null else routing.multiRoute(origin, stops.map { it.position }, mode)
    }
    return route
}

/** True when [route] starts at "You" for [stops] (the origin plus every stop). */
fun startsAtYou(route: MultiRoute?, stops: List<PathStop>): Boolean = route != null && route.points.size == stops.size + 1

/**
 * The v1.1.0 disclosure in the UI (slice R1; FEAT-LOCATION-CONSENT v1.1.0 §3). [allowed] is
 * null until read, then true once the consent in force was given on the v1.1.0 wording. A user
 * on the earlier wording is shown the new one once a session, before the first route request.
 * Alarms keep working on the earlier consent; "Not now" records nothing and keeps lines and
 * orders straight. "Continue" writes a new ConsentRecord row (Law 12).
 */
class RouteConsent(private val consent: ConsentApi, private val gate: RouteDisclosureGate) {
    var allowed by mutableStateOf<Boolean?>(null)
        private set
    var showing by mutableStateOf(false)
        private set
    private var asked = false

    suspend fun load() {
        gate.allowed = (consent.inForceVersion(ConsentKind.LOCATION_DISCLOSURE) ?: 0) >= DisclosureVersion.ROUTES
        allowed = gate.allowed
    }

    /** A consent was just recorded on the current wording (either disclosure). */
    fun granted() {
        gate.allowed = true
        allowed = true
    }

    fun askIfNeeded(wantsRoad: Boolean) {
        if (wantsRoad && allowed == false && !asked) {
            asked = true
            showing = true
        }
    }

    /** "Start guidance" needs the v1.1.0 wording: show it now, even if it was declined earlier this session. */
    fun ask() {
        if (allowed == false) showing = true
    }

    suspend fun accept() {
        consent.record(ConsentKind.LOCATION_DISCLOSURE, granted = true)
        granted()
        showing = false
    }

    fun decline() {
        showing = false
    }
}

@Composable
fun rememberRouteConsent(consent: ConsentApi, gate: RouteDisclosureGate): RouteConsent {
    val state = remember(consent, gate) { RouteConsent(consent, gate) }
    LaunchedEffect(state) { state.load() }
    return state
}

/** Shows the v1.1.0 disclosure when [wantsRoad] first needs it, unless the first disclosure is open. */
@Composable
fun RouteConsentPrompt(state: RouteConsent, wantsRoad: Boolean, otherDisclosureOpen: Boolean, onAccepted: () -> Unit) {
    val scope = rememberCoroutineScope()
    LaunchedEffect(wantsRoad, state.allowed, otherDisclosureOpen) { if (!otherDisclosureOpen) state.askIfNeeded(wantsRoad) }
    if (state.showing && !otherDisclosureOpen) {
        RouteDisclosureDialog(
            onAccept = {
                scope.launch {
                    state.accept()
                    onAccepted()
                }
            },
            onDecline = state::decline,
        )
    }
}

/**
 * The v1.1.0 disclosure for a user whose consent was given on the earlier wording
 * (FEAT-LOCATION-CONSENT v1.1.0 §3), in its own full-screen window like the first one. Back or
 * outside is "Not now".
 */
@Composable
fun RouteDisclosureDialog(onAccept: () -> Unit, onDecline: () -> Unit) {
    Dialog(
        onDismissRequest = onDecline,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false, dismissOnClickOutside = false),
    ) {
        FullScreenDialogWindow()
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            DisclosureScreen(onAccept = onAccept, onDecline = onDecline)
        }
    }
}
