package io.github.vedantjoshi23.kairos.gateway

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/*
 * The guidance contract (ADR-0013 point 5; FEAT-PROVIDER-GATEWAY v1.2.1 §3; DOM-GATEWAY v1.2.0
 * Invariant 4). The request is coordinates and the mode only (point 7; Law 5). The answer's
 * `route` is one directions route in the schema maplibre-navigation-android core 5.0.1 reads
 * (its DirectionsRoute: Mapbox Directions v5 field names, polyline6 geometry, [lon, lat]
 * positions), the same whichever provider served it, so the provider can be swapped on the
 * server with no app release.
 */

/**
 * [origin] is the user's position; [stops] are the remaining stops in the trip's order (1 to
 * 10); [profile] is foot, bike or car. There is no guidance on Rail (FEAT-TURN-BY-TURN v0.2.0).
 */
@Serializable
data class GuidanceRequest(val origin: Point, val stops: List<Point>, val profile: String)

/**
 * [provider] names the adapter that answered (valhalla or osrm), for diagnostics only: the app
 * reads [route] the same either way. Attribution and the "fix the map" link are the FOSSGIS
 * terms' requirement (R11).
 */
@Serializable
data class GuidanceResponse(
    val profile: String,
    val provider: String,
    val route: GuidanceRouteDto,
    val attribution: String,
    val attributionUrl: String,
    val fixTheMapUrl: String,
)

/** The SDK's DirectionsRoute. [geometry] is the whole line as a precision-6 polyline. */
@Serializable
data class GuidanceRouteDto(
    val geometry: String,
    val legs: List<GuidanceLegDto>,
    val distance: Double,
    val duration: Double,
    val weight: Double,
    @SerialName("weight_name") val weightName: String,
    /** Instructions are English (KC-076), with metric distances. */
    @SerialName("voiceLocale") val voiceLocale: String = "en-US",
)

/** One leg per stop: the origin to the first stop, then stop to stop. The last step is the arrival. */
@Serializable
data class GuidanceLegDto(val distance: Double, val duration: Double, val summary: String, val steps: List<GuidanceStepDto>)

@Serializable
data class GuidanceStepDto(
    val geometry: String,
    val distance: Double,
    val duration: Double,
    val name: String,
    val ref: String? = null,
    val destinations: String? = null,
    val mode: String,
    @SerialName("rotary_name") val rotaryName: String? = null,
    val maneuver: ManeuverDto,
    /** Spoken prompts for the maneuver that ends this step, by metres still to go on it. */
    val voiceInstructions: List<VoiceInstructionDto>,
    /** Banner text for the maneuver that ends this step. Empty on an arrival step. */
    val bannerInstructions: List<BannerInstructionDto>,
    @SerialName("driving_side") val drivingSide: String? = null,
    val weight: Double,
    val intersections: List<IntersectionDto>? = null,
)

/** [location] is [lon, lat]. [type] and [modifier] use the SDK's enum names only. */
@Serializable
data class ManeuverDto(
    val location: List<Double>,
    @SerialName("bearing_before") val bearingBefore: Double,
    @SerialName("bearing_after") val bearingAfter: Double,
    val instruction: String,
    val type: String,
    val modifier: String? = null,
    val exit: Int? = null,
)

@Serializable
data class VoiceInstructionDto(val distanceAlongGeometry: Double, val announcement: String, val ssmlAnnouncement: String)

@Serializable
data class BannerInstructionDto(val distanceAlongGeometry: Double, val primary: BannerTextDto, val secondary: BannerTextDto? = null, val sub: BannerTextDto? = null)

@Serializable
data class BannerTextDto(
    val text: String,
    val components: List<BannerComponentDto>,
    val type: String? = null,
    val modifier: String? = null,
    val degrees: Double? = null,
    @SerialName("driving_side") val drivingSide: String? = null,
)

@Serializable
data class BannerComponentDto(val text: String, val type: String)

@Serializable
data class IntersectionDto(
    val location: List<Double>,
    val bearings: List<Int>? = null,
    val entry: List<Boolean>? = null,
    @SerialName("in") val inIndex: Int? = null,
    @SerialName("out") val outIndex: Int? = null,
    @SerialName("geometry_index") val geometryIndex: Int? = null,
)

/** The guidance answer leaves absent optional fields out, as the SDK's own encoder does. */
val GuidanceJson = Json {
    encodeDefaults = true
    explicitNulls = false
}
