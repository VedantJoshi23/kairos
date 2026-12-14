package io.github.vedantjoshi23.kairos.gateway

/** Wall-clock milliseconds; tests pass a fake. */
fun interface Clock {
    fun nowMs(): Long

    companion object {
        val SYSTEM = Clock { System.currentTimeMillis() }
    }
}

/**
 * Per-client caps per minute (FEAT-PROVIDER-GATEWAY §3; STD-API rule 5). nginx `limit_req`
 * (2 r/s, burst 10) sits in front of these as defence in depth.
 */
data class ClientLimits(
    val searchPerMinute: Int = 30,
    val reversePerMinute: Int = 20,
    val routePerMinute: Int = 10,
    /** ADR-0012 point 2: the multi-stop route, at most 6 a minute per client. */
    val multiRoutePerMinute: Int = 6,
    /** ADR-0013 point 6: guidance, at most 4 a minute and 30 an hour per client. */
    val guidancePerMinute: Int = 4,
    val guidancePerHour: Int = 30,
)

/**
 * Aggregate provider pacing (DOM-GATEWAY Invariant 1; R10): the minimum gap between two
 * requests to one provider, across every client. Nominatim and OSRM publish 1 request per
 * second (KC-088, KC-089); Photon is fair use (KC-090), held to 2 per second here.
 */
data class ProviderPacing(
    val photonIntervalMs: Long = 500,
    val nominatimIntervalMs: Long = 1_000,
    val osrmIntervalMs: Long = 1_000,
    /** A request that would wait longer than this for its slot is refused (503), never queued. */
    val maxQueueWaitMs: Long = 3_000,
    /** After a provider answers 429, nothing is sent to it for this long. */
    val coolOffMs: Long = 60_000,
)

/** Gateway settings. Every field has a default; [fromEnv] reads the overrides. */
data class GatewayConfig(
    val host: String = "127.0.0.1",
    val port: Int = 8787,
    val userAgent: String = DEFAULT_USER_AGENT,
    val photonUrl: String = "https://photon.komoot.io",
    val nominatimUrl: String = "https://nominatim.openstreetmap.org",
    /** `{profile}` is car, bike or foot (the FOSSGIS-hosted OSRM demo, ADR-0004). */
    val osrmUrlTemplate: String = "https://routing.openstreetmap.de/routed-{profile}/route/v1/driving/",
    /** The same demo's `trip` service, for the suggested order of visit (ADR-0012 point 1). */
    val osrmTripUrlTemplate: String = "https://routing.openstreetmap.de/routed-{profile}/trip/v1/driving/",
    /** FOSSGIS Valhalla (KC-249): the same terms and the same 1 request/s as the OSRM demo. */
    val valhallaUrl: String = "https://valhalla1.openstreetmap.de",
    /** The guidance provider tried first, valhalla or osrm; swapped here, never in the app (ADR-0013 point 5). */
    val guidanceProvider: String = Providers.VALHALLA,
    /** Whether guidance tries the other provider when the first is unavailable. */
    val guidanceFallback: Boolean = true,
    val providerTimeoutMs: Long = 6_000,
    /** The longest a search waits for its boost query, pacing slot included, before answering without it (ADR-0014). */
    val boostTimeoutMs: Long = 3_000,
    val limits: ClientLimits = ClientLimits(),
    val pacing: ProviderPacing = ProviderPacing(),
) {
    companion object {
        const val VERSION = "0.4.0"

        /** R10: an identifying User-Agent with a contact point (KC-088). */
        const val DEFAULT_USER_AGENT = "KairosGateway/$VERSION (+https://github.com/VedantJoshi23/kairos)"

        val GUIDANCE_PROVIDERS = setOf(Providers.VALHALLA, Providers.OSRM)

        fun fromEnv(env: Map<String, String> = System.getenv()): GatewayConfig {
            val d = GatewayConfig()
            return GatewayConfig(
                host = env["KAIROS_HOST"] ?: d.host,
                port = env["KAIROS_PORT"]?.toIntOrNull() ?: d.port,
                userAgent = env["KAIROS_USER_AGENT"] ?: d.userAgent,
                photonUrl = env["KAIROS_PHOTON_URL"] ?: d.photonUrl,
                nominatimUrl = env["KAIROS_NOMINATIM_URL"] ?: d.nominatimUrl,
                osrmUrlTemplate = env["KAIROS_OSRM_URL_TEMPLATE"] ?: d.osrmUrlTemplate,
                osrmTripUrlTemplate = env["KAIROS_OSRM_TRIP_URL_TEMPLATE"] ?: d.osrmTripUrlTemplate,
                valhallaUrl = env["KAIROS_VALHALLA_URL"] ?: d.valhallaUrl,
                guidanceProvider = env["KAIROS_GUIDANCE_PROVIDER"]?.lowercase()?.takeIf { it in GUIDANCE_PROVIDERS } ?: d.guidanceProvider,
                guidanceFallback = env["KAIROS_GUIDANCE_FALLBACK"]?.toBooleanStrictOrNull() ?: d.guidanceFallback,
                providerTimeoutMs = env["KAIROS_PROVIDER_TIMEOUT_MS"]?.toLongOrNull() ?: d.providerTimeoutMs,
            )
        }
    }
}
