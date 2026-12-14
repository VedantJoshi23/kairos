package io.github.vedantjoshi23.kairos.feature.routing.domain

import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.routing.api.PreviewUnavailable
import io.github.vedantjoshi23.kairos.feature.routing.api.RouteMode
import io.github.vedantjoshi23.kairos.feature.routing.api.RoutePreview
import io.github.vedantjoshi23.kairos.feature.routing.api.RoutingApi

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
 * [RoutingApi] with the gateway (slice 3; FEAT-ROUTE-PREVIEW v1.0.1, with the v1.2.0 profiles
 * and Rail rule). [preview] asks the gateway's road router; the order of visit and the errand
 * line stay on the device until slice R1. Nothing here touches an alarm (Law 2).
 */
class GatewayRouting(
    private val port: RoutePort,
    private val offline: OfflineRouting = OfflineRouting(),
) : RoutingApi by offline {
    override suspend fun preview(from: LatLng, to: LatLng, mode: RouteMode): RoutePreview {
        val profile = profileOf(mode) ?: return OfflineRouting.railPreview(from, to)
        return when (val answer = port.route(from, to, profile)) {
            is RouteAnswer.Ok -> RoutePreview.Road(answer.points, answer.distanceM, answer.durationS, mode, roadLabel(mode), answer.attribution, answer.fixTheMapUrl)
            RouteAnswer.Offline -> RoutePreview.Unavailable(PreviewUnavailable.OFFLINE)
            RouteAnswer.NoRoute -> RoutePreview.Unavailable(PreviewUnavailable.NO_ROUTE)
            RouteAnswer.Busy, RouteAnswer.Failed -> RoutePreview.Unavailable(PreviewUnavailable.BUSY)
        }
    }

    companion object {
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
