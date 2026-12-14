package io.github.vedantjoshi23.kairos.gateway

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlin.math.floor
import kotlin.math.roundToLong

/**
 * The guidance adapters (ADR-0013 point 5; DOM-GATEWAY v1.2.0 §2): FOSSGIS Valhalla, whose
 * `format=osrm` answer already carries banner and voice text, and the OSRM demo with
 * `steps=true`, for which the gateway writes the English text itself. Both answers are
 * normalised into one [GuidanceRouteDto], so which provider serves is a server setting
 * ([GatewayConfig.guidanceProvider]), with the other as the fallback when the first is
 * unavailable (Invariant 4). Both are FOSSGIS routing servers, held together to one request a
 * second through the OSRM gate (KC-248; Invariant 1). Answers are cached by coarsened points.
 */
class GuidanceProviders(private val config: GatewayConfig, private val providers: Providers, clock: Clock, private val metrics: Metrics) {
    private val cache = TtlCache<String, GuidanceRouteDto>(500, 10 * 60_000L, clock)

    /** [points] (already coarsened) are the origin, then the stops in order. Returns the provider that answered, with its outcome. */
    suspend fun guide(points: List<Point>, profile: String): Pair<String, Outcome<GuidanceRouteDto>> {
        val first = config.guidanceProvider
        val outcome = route(first, points, profile)
        if (outcome != Outcome.Unavailable || !config.guidanceFallback) return first to outcome
        val second = if (first == Providers.VALHALLA) Providers.OSRM else Providers.VALHALLA
        metrics.count("guidance_fallback_total", second)
        return second to route(second, points, profile)
    }

    private suspend fun route(provider: String, points: List<Point>, profile: String): Outcome<GuidanceRouteDto> {
        val key = (listOf(provider, profile) + points.flatMap { listOf(it.lat, it.lon) }).joinToString("|")
        cache.get(key)?.let { return Outcome.Ok(it) }
        val f = if (provider == Providers.VALHALLA) {
            providers.fetch(providers.osrm, config.valhallaUrl.trimEnd('/') + "/route", listOf("json" to valhallaQuery(points, profile)), Providers.VALHALLA)
        } else {
            val url = config.osrmUrlTemplate.replace("{profile}", profile) + points.joinToString(";") { "${it.lon.plain()},${it.lat.plain()}" }
            providers.fetch(providers.osrm, url, listOf("steps" to "true", "geometries" to "polyline6", "overview" to "full", "alternatives" to "false"))
        }
        val text = when (f) {
            is Fetch.Body -> f.text
            // Both explain NoRoute and NoSegment in a 400 body.
            is Fetch.Status -> if (f.code == 400) f.text else return Outcome.Unavailable
            else -> return f.asFailure()
        }
        return parseGuidance(text, points.size - 1, profile, generateText = provider == Providers.OSRM).also { if (it is Outcome.Ok) cache.put(key, it.value) }
    }

    companion object {
        /** Valhalla's costing for each profile. */
        val COSTING = mapOf("foot" to "pedestrian", "bike" to "bicycle", "car" to "auto")

        /** The Valhalla request: every point a leg break, OSRM-format output with banner and voice text in English, metric. */
        fun valhallaQuery(points: List<Point>, profile: String): String = buildJsonObject {
            putJsonArray("locations") {
                points.forEach {
                    addJsonObject {
                        put("lat", it.lat)
                        put("lon", it.lon)
                        put("type", "break")
                    }
                }
            }
            put("costing", COSTING.getValue(profile))
            put("format", "osrm")
            put("shape_format", "polyline6")
            put("banner_instructions", true)
            put("voice_instructions", true)
            putJsonObject("directions_options") {
                put("units", "kilometers")
                put("language", "en-US")
            }
        }.toString()
    }
}

/* ---- Provider answers, read leniently: only these fields survive normalisation. ---- */

private val ProviderJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
}

@Serializable
internal data class RawDirections(val code: String? = null, val routes: List<RawRoute> = emptyList())

@Serializable
internal data class RawRoute(
    val geometry: String,
    val distance: Double,
    val duration: Double,
    val weight: Double? = null,
    @SerialName("weight_name") val weightName: String? = null,
    val legs: List<RawLeg> = emptyList(),
)

@Serializable
internal data class RawLeg(val distance: Double, val duration: Double, val summary: String? = null, val steps: List<RawStep> = emptyList())

@Serializable
internal data class RawStep(
    val geometry: String,
    val distance: Double,
    val duration: Double,
    val name: String? = null,
    val ref: String? = null,
    val destinations: String? = null,
    val mode: String? = null,
    @SerialName("rotary_name") val rotaryName: String? = null,
    val maneuver: RawManeuver,
    val voiceInstructions: List<RawVoice>? = null,
    val bannerInstructions: List<RawBanner>? = null,
    @SerialName("driving_side") val drivingSide: String? = null,
    val weight: Double? = null,
    val intersections: List<RawIntersection>? = null,
)

@Serializable
internal data class RawManeuver(
    val location: List<Double>,
    @SerialName("bearing_before") val bearingBefore: Double = 0.0,
    @SerialName("bearing_after") val bearingAfter: Double = 0.0,
    val instruction: String? = null,
    val type: String? = null,
    val modifier: String? = null,
    val exit: Int? = null,
)

@Serializable
internal data class RawVoice(val distanceAlongGeometry: Double, val announcement: String? = null, val ssmlAnnouncement: String? = null)

@Serializable
internal data class RawBanner(val distanceAlongGeometry: Double, val primary: RawBannerText, val secondary: RawBannerText? = null)

@Serializable
internal data class RawBannerText(
    val text: String,
    val type: String? = null,
    val modifier: String? = null,
    val degrees: Double? = null,
    @SerialName("driving_side") val drivingSide: String? = null,
    val components: List<RawComponent>? = null,
)

@Serializable
internal data class RawComponent(val text: String? = null, val type: String? = null)

@Serializable
internal data class RawIntersection(
    val location: List<Double>,
    val bearings: List<Int>? = null,
    val entry: List<Boolean>? = null,
    @SerialName("in") val inIndex: Int? = null,
    @SerialName("out") val outIndex: Int? = null,
    @SerialName("geometry_index") val geometryIndex: Int? = null,
)

/**
 * A Valhalla (`format=osrm`) or OSRM (`steps=true`) answer as the guidance route, for a trip of
 * [legCount] legs. With [generateText] (OSRM) every instruction, banner and voice prompt is the
 * gateway's own English; otherwise the provider's text is kept and only what it lacks is
 * written. NoRoute and NoSegment are [Outcome.NoRoute]; anything malformed is unavailable.
 */
internal fun parseGuidance(text: String, legCount: Int, profile: String, generateText: Boolean): Outcome<GuidanceRouteDto> {
    val raw = runCatching { ProviderJson.decodeFromString(RawDirections.serializer(), text) }.getOrNull() ?: return Outcome.Unavailable
    return when (raw.code) {
        "Ok" -> raw.routes.firstOrNull()?.let { runCatching { normaliseGuidance(it, legCount, profile, generateText) }.getOrNull() }?.let { Outcome.Ok(it) } ?: Outcome.Unavailable
        "NoRoute", "NoSegment" -> Outcome.NoRoute
        else -> Outcome.Unavailable
    }
}

/** The SDK's maneuver types (StepManeuver.Type); anything else is read as a turn. */
internal val MANEUVER_TYPES = setOf(
    "turn", "new name", "depart", "arrive", "merge", "on ramp", "off ramp", "fork", "end of road", "continue",
    "roundabout", "rotary", "roundabout turn", "notification", "exit roundabout", "exit rotary", "use lane",
)

/** The SDK's modifiers (ManeuverModifier.Type); anything else is dropped. */
internal val MODIFIERS = setOf("uturn", "sharp right", "right", "slight right", "straight", "slight left", "left", "sharp left")

private val COMPONENT_TYPES = setOf("text", "icon", "delimiter", "exit-number", "exit")
private val MODES = setOf("driving", "walking", "cycling", "ferry", "train", "unaccessible")
private val PROFILE_MODE = mapOf("foot" to "walking", "bike" to "cycling", "car" to "driving")

private fun normaliseGuidance(raw: RawRoute, legCount: Int, profile: String, generateText: Boolean): GuidanceRouteDto? {
    if (raw.legs.size != legCount || decodePolyline6(raw.geometry).size < 2) return null
    val legs = raw.legs.mapIndexed { li, leg ->
        if (leg.steps.isEmpty()) return null
        val lastLeg = li == raw.legs.lastIndex
        val maneuvers = leg.steps.map { s -> normaliseManeuver(s, lastLeg) ?: return null }
        val steps = leg.steps.mapIndexed { i, s ->
            if (decodePolyline6(s.geometry).isEmpty()) return null
            val m = maneuvers[i]
            val instruction = s.maneuver.instruction?.trim()?.takeUnless { generateText || it.isEmpty() } ?: m.phrase.now
            val next = maneuvers.getOrNull(i + 1)
            val voice = s.voiceInstructions.orEmpty().mapNotNull { it.normalise() }.takeUnless { generateText || it.isEmpty() }
                ?: next?.let { generatedVoice(i, s.distance, instruction, it.phrase, profile) }.orEmpty()
            val banners = s.bannerInstructions.orEmpty().mapNotNull { it.normalise() }.takeUnless { generateText || it.isEmpty() }
                ?: next?.let { listOf(generatedBanner(s.distance, it)) }.orEmpty()
            GuidanceStepDto(
                geometry = s.geometry,
                distance = r1(s.distance),
                duration = r1(s.duration),
                name = s.name?.trim().orEmpty(),
                ref = s.ref?.trim()?.ifEmpty { null },
                destinations = s.destinations?.trim()?.ifEmpty { null },
                mode = s.mode?.takeIf { it in MODES } ?: PROFILE_MODE.getValue(profile),
                rotaryName = s.rotaryName?.trim()?.ifEmpty { null },
                maneuver = ManeuverDto(m.location, s.maneuver.bearingBefore, s.maneuver.bearingAfter, instruction, m.type, m.modifier, m.exit),
                voiceInstructions = voice,
                bannerInstructions = banners,
                drivingSide = s.drivingSide?.takeIf { it == "left" || it == "right" },
                weight = r1(s.weight ?: s.duration),
                intersections = s.intersections?.mapNotNull { x ->
                    x.location.toLonLat()?.let { IntersectionDto(it, x.bearings, x.entry, x.inIndex, x.outIndex, x.geometryIndex) }
                },
            )
        }
        GuidanceLegDto(r1(leg.distance), r1(leg.duration), leg.summary?.trim().orEmpty(), steps)
    }
    return GuidanceRouteDto(raw.geometry, legs, r1(raw.distance), r1(raw.duration), r1(raw.weight ?: raw.duration), raw.weightName ?: "duration")
}

private class Maneuver(val location: List<Double>, val type: String, val modifier: String?, val exit: Int?, val road: String?, val phrase: Phrase)

private fun normaliseManeuver(s: RawStep, lastLeg: Boolean): Maneuver? {
    val location = s.maneuver.location.toLonLat() ?: return null
    val type = s.maneuver.type?.takeIf { it in MANEUVER_TYPES } ?: "turn"
    val modifier = s.maneuver.modifier?.takeIf { it in MODIFIERS }
    val exit = s.maneuver.exit?.takeIf { it in 1..20 }
    val road = s.name?.trim()?.ifEmpty { null } ?: s.ref?.trim()?.ifEmpty { null }
    return Maneuver(location, type, modifier, exit, road, phrase(type, modifier, exit, road, s.maneuver.bearingAfter, lastLeg, s.destinations?.trim()?.ifEmpty { null }))
}

private fun List<Double>.toLonLat(): List<Double>? {
    if (size < 2) return null
    val (lon, lat) = this
    if (!lon.isFinite() || !lat.isFinite() || lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
    return listOf(Coarse.round(lon, 6), Coarse.round(lat, 6))
}

private fun RawVoice.normalise(): VoiceInstructionDto? {
    val text = announcement?.trim()?.ifEmpty { null } ?: return null
    if (!distanceAlongGeometry.isFinite() || distanceAlongGeometry < 0) return null
    return VoiceInstructionDto(r1(distanceAlongGeometry), text, ssml(text))
}

private fun RawBanner.normalise(): BannerInstructionDto? {
    if (!distanceAlongGeometry.isFinite() || distanceAlongGeometry < 0) return null
    return BannerInstructionDto(r1(distanceAlongGeometry), primary.normalise() ?: return null, secondary?.normalise())
}

private fun RawBannerText.normalise(): BannerTextDto? {
    val t = text.trim().ifEmpty { null } ?: return null
    val parts = this.components.orEmpty().mapNotNull { c ->
        val ct = c.text?.trim()?.ifEmpty { null } ?: return@mapNotNull null
        c.type?.takeIf { it in COMPONENT_TYPES }?.let { BannerComponentDto(ct, it) }
    }.ifEmpty { listOf(BannerComponentDto(t, "text")) }
    return BannerTextDto(
        t,
        parts,
        type?.takeIf { it in MANEUVER_TYPES },
        modifier?.takeIf { it in MODIFIERS },
        degrees?.takeIf { it.isFinite() },
        drivingSide?.takeIf { it == "left" || it == "right" },
    )
}

private fun r1(v: Double) = Coarse.round(v, 1)

/* ---- The gateway's English (KC-076): instruction, banner and voice text for OSRM. ---- */

/** [now] is said at the maneuver ("Turn left onto MG Road"); [ahead] follows "In 200 meters, ". */
internal data class Phrase(val now: String, val ahead: String)

internal fun phrase(type: String, modifier: String?, exit: Int?, road: String?, bearingAfter: Double, lastLeg: Boolean, destinations: String? = null): Phrase {
    val onto = road?.let { " onto $it" } ?: ""
    val side = when {
        modifier == null -> null
        modifier.endsWith("left") -> "left"
        modifier.endsWith("right") -> "right"
        else -> null
    }
    val now = when (type) {
        "depart" -> "Head ${cardinal(bearingAfter)}" + (road?.let { " on $it" } ?: "")
        "arrive" -> return if (lastLeg) {
            Phrase("You have arrived at your destination", "you will arrive at your destination")
        } else {
            Phrase("You have arrived at your stop", "you will arrive at your stop")
        }
        "turn", "notification" -> turn(modifier) + onto
        "end of road" -> "At the end of the road, " + lowerFirst(turn(modifier)) + onto
        "new name" -> if (road != null) "Continue onto $road" else "Continue"
        "continue" -> when (modifier) {
            "uturn" -> "Make a U-turn$onto"
            "slight left", "slight right" -> "Continue slightly $side$onto"
            "left", "right", "sharp left", "sharp right" -> turn(modifier) + onto
            else -> "Continue$onto"
        }
        "merge" -> "Merge" + (side?.let { " $it" } ?: "") + onto
        "on ramp" -> "Take the ramp" + (side?.let { " on the $it" } ?: "") + onto
        "off ramp" -> "Take the exit" + (side?.let { " on the $it" } ?: "") + (road?.let { " onto $it" } ?: destinations?.let { " towards $it" } ?: "")
        "fork" -> "Keep ${side ?: "straight"} at the fork$onto"
        "roundabout", "rotary" -> if (exit != null) "Enter the roundabout and take the ${ordinal(exit)} exit$onto" else "Enter the roundabout$onto"
        "roundabout turn" -> "At the roundabout, " + lowerFirst(turn(modifier)) + onto
        "exit roundabout", "exit rotary" -> "Exit the roundabout$onto"
        "use lane" -> "Keep ${side ?: "straight"}$onto"
        else -> "Continue$onto"
    }
    return Phrase(now, lowerFirst(now))
}

private fun turn(modifier: String?) = when (modifier) {
    "uturn" -> "Make a U-turn"
    "straight" -> "Go straight"
    "slight left" -> "Make a slight left"
    "slight right" -> "Make a slight right"
    "sharp left" -> "Make a sharp left"
    "sharp right" -> "Make a sharp right"
    "left" -> "Turn left"
    "right" -> "Turn right"
    else -> "Continue"
}

private fun lowerFirst(s: String) = s.replaceFirstChar { it.lowercaseChar() }

internal fun cardinal(bearing: Double): String {
    val names = listOf("north", "northeast", "east", "southeast", "south", "southwest", "west", "northwest")
    val b = ((bearing % 360) + 360) % 360
    return names[(floor((b + 22.5) / 45).toInt()) % 8]
}

internal fun ordinal(n: Int): String = listOf("first", "second", "third", "fourth", "fifth", "sixth", "seventh", "eighth", "ninth", "tenth").getOrNull(n - 1) ?: "${n}th"

/** A distance as spoken: metres in tens below 100, in fifties below 1 km, then kilometres to one decimal. */
internal fun spokenDistance(m: Double): String = when {
    m >= 950 -> {
        val km = (m / 100).roundToLong() / 10.0
        if (km == floor(km)) "${km.toLong()} kilometer${if (km.toLong() == 1L) "" else "s"}" else "$km kilometers"
    }
    m >= 100 -> "${(m / 50).roundToLong() * 50} meters"
    else -> "${maxOf(10L, (m / 10).roundToLong() * 10)} meters"
}

/** When prompts are spoken, in metres before the maneuver: [advance] ("In 200 meters, …") and [near] (the maneuver itself). */
private data class Cadence(val advance: Double, val near: Double)

private val CADENCE = mapOf("foot" to Cadence(100.0, 30.0), "bike" to Cadence(200.0, 50.0), "car" to Cadence(500.0, 120.0))

/**
 * Voice prompts on step [index] (length [d]) for the maneuver that ends it ([next]): the
 * departure (joined to the first maneuver when that is close), "Continue for" on a long step,
 * an advance prompt, and the maneuver itself. Distances along the step strictly decrease.
 */
private fun generatedVoice(index: Int, d: Double, departure: String, next: Phrase, profile: String): List<VoiceInstructionDto> {
    val c = CADENCE.getValue(profile)
    val prompts = mutableListOf<Pair<Double, String>>()
    if (index == 0 && d <= 2 * c.near) return listOf(voice(d, "$departure, then ${next.ahead}."))
    if (index == 0) {
        prompts += d to "$departure."
    } else if (d >= 2 * c.advance) {
        prompts += d to "Continue for ${spokenDistance(d)}."
    }
    if (d > c.advance + c.near) prompts += c.advance to "In ${spokenDistance(c.advance)}, ${next.ahead}."
    prompts += minOf(c.near, d) to "${next.now}."
    return prompts.distinctBy { it.first }.map { (at, text) -> voice(at, text) }
}

private fun voice(at: Double, text: String) = VoiceInstructionDto(r1(at), text, ssml(text))

private fun ssml(text: String) = "<speak>" + text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;") + "</speak>"

/** The banner for the maneuver that ends a step: the road it leads onto, or the instruction. */
private fun generatedBanner(d: Double, next: Maneuver): BannerInstructionDto {
    val text = when {
        next.type == "arrive" -> if (next.phrase.now.endsWith("destination")) "Your destination" else "Your stop"
        next.road != null -> next.road
        else -> next.phrase.now
    }
    return BannerInstructionDto(r1(d), BannerTextDto(text, listOf(BannerComponentDto(text, "text")), next.type, next.modifier))
}

/** A precision-6 encoded polyline as [lon, lat] pairs; empty if it is malformed or out of range. */
internal fun decodePolyline6(encoded: String): List<List<Double>> {
    val out = mutableListOf<List<Double>>()
    var i = 0
    var lat = 0L
    var lon = 0L
    fun next(): Long? {
        var result = 0L
        var shift = 0
        while (true) {
            if (i >= encoded.length || shift > 60) return null
            val b = encoded[i++].code - 63
            if (b < 0 || b > 63) return null
            result = result or ((b and 0x1f).toLong() shl shift)
            shift += 5
            if (b < 0x20) break
        }
        return if ((result and 1L) != 0L) (result shr 1).inv() else result shr 1
    }
    while (i < encoded.length) {
        lat += next() ?: return emptyList()
        lon += next() ?: return emptyList()
        val la = lat / 1e6
        val lo = lon / 1e6
        if (la !in -90.0..90.0 || lo !in -180.0..180.0) return emptyList()
        out += listOf(lo, la)
    }
    return out
}
