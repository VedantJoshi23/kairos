package io.github.vedantjoshi23.kairos.feature.location.api

import kotlinx.coroutines.flow.Flow

/**
 * Fix stream from BC2. Fixes flow only while collected, and only when
 * [io.github.vedantjoshi23.kairos.feature.location.api.LocationAccess] allows it (Law 3).
 * [tripActive] marks collection by the trip foreground service; any other collector is
 * the in-use UI.
 */
interface LocationSource {
    fun fixes(tripActive: Boolean): Flow<LocationFixDto>
}

/**
 * The cadence hint for trip-scope fixes (DOM-LOCATION v1.1.0 §4). GUIDANCE asks high-accuracy
 * fixes at about 1 s while turn-by-turn guidance runs; it can only make fixes denser than
 * NORMAL, never sparser, and it is ignored outside trip scope.
 */
enum class SamplingHint { NORMAL, GUIDANCE }

/** Sets the hint for the trip-scope fix stream at once (it reverts when set back to NORMAL). */
interface SamplingHints {
    fun set(hint: SamplingHint)
}

interface LocationAccessProvider {
    fun current(): LocationAccess
}

/** ConsentRecord is owned by BC2 for every kind (ARCH-SYSTEM v1.1.0). */
interface ConsentApi {
    suspend fun record(kind: ConsentKind, granted: Boolean)
    suspend fun withdraw(kind: ConsentKind)
    suspend fun isInForce(kind: ConsentKind): Boolean

    /**
     * True once the user was shown this disclosure, whatever they chose: a declined or withdrawn
     * consent leaves its record (Law 12). False for a user who was never asked, so the map does not
     * nag them (DIV-027).
     */
    suspend fun wasAsked(kind: ConsentKind): Boolean = false

    /** When the consent now in force was given (wall-clock ms), or null if none is in force. Read-only, for Settings. */
    suspend fun recordedAtMillis(kind: ConsentKind): Long? = null

    /**
     * The disclosure wording ([DisclosureVersion]) of the consent now in force, or null if none
     * is in force (FEAT-LOCATION-CONSENT v1.1.0 §3). [record] always stores the current wording.
     */
    suspend fun inForceVersion(kind: ConsentKind): Int? = null

    /**
     * Local erasure (Law 6): deletes every consent record of every kind from the device, so the
     * disclosure is shown again. True only when the store is confirmed empty. Not a withdrawal:
     * withdrawal keeps the record (Law 12); this is the user erasing their own data.
     */
    suspend fun eraseAll(): Boolean
}

/**
 * The prominent disclosure's wording, recorded with each consent (FEAT-LOCATION-CONSENT v1.1.0
 * §3; v1.2.0). A consent of an earlier wording still covers alarms and locate-me, and (from [ROUTES])
 * route and order requests and guidance. A consent never covers a purpose added later: parking and
 * reveal will need the version that adds their lines, shown before their first use, and the reveal
 * gate's `disclosureListsExploration` must come from `inForceVersion` at least that version.
 */
object DisclosureVersion {
    /** v1.0.0: alarms, locate-me, parking and the exploration map. */
    const val FIRST = 1

    /** v1.1.0: adds errand route and order requests and turn-by-turn guidance (ADR-0012, ADR-0013). */
    const val ROUTES = 2

    const val CURRENT = ROUTES
}

/**
 * Debug-build-only movement simulator (owner request, EVD-055): feeds synthetic fixes
 * moving from [from] through stops into the real fix stream so the real trip engine can be
 * tested without travelling. Inert in release builds. It is not the J12 demo and is
 * never used as Play declaration evidence (STD-COMPLIANCE rule 1).
 */
interface DevMovementSimulator {
    val available: Boolean
    val active: kotlinx.coroutines.flow.StateFlow<Boolean>

    /** Drives to [to] and stays there. */
    fun start(from: io.github.vedantjoshi23.kairos.core.kernel.LatLng, to: io.github.vedantjoshi23.kairos.core.kernel.LatLng, speedMps: Double) =
        startRoute(from, listOf(to), speedMps) { false }

    /**
     * Drives through [stops] in order and stays at the last. At each stop it waits a few
     * seconds, then for as long as [holdAt] (the stop's index) is true, then drives on.
     */
    fun startRoute(
        from: io.github.vedantjoshi23.kairos.core.kernel.LatLng,
        stops: List<io.github.vedantjoshi23.kairos.core.kernel.LatLng>,
        speedMps: Double,
        holdAt: (Int) -> Boolean,
    )

    fun stop()
}
