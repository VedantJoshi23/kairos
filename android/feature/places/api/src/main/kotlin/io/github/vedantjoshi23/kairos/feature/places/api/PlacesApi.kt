package io.github.vedantjoshi23.kairos.feature.places.api

import io.github.vedantjoshi23.kairos.core.kernel.LatLng

/** A place found by search. [osmKey] and [osmValue] are its OSM tag when the source gives one (e.g. railway, station). */
data class Place(
    val name: String,
    val detail: String?,
    val position: LatLng,
    val osmKey: String? = null,
    val osmValue: String? = null,
)

/** Where results came from. */
enum class SearchSource { ONLINE, OFFLINE }

/** Why online results are missing (FEAT-PLACE-SEARCH §3, §7). The visible text and the TalkBack text are the same. */
enum class SearchNotice(val text: String) {
    OFFLINE("You're offline. Search needs a connection; long-press the map to drop a pin."),
    UNAVAILABLE("Online search is busy right now. Try again shortly, or long-press the map to drop a pin."),
}

/**
 * One search's answer. [attribution] is the provider's credit, shown with online results
 * (R11). [notice] says why online results are missing; offline results then come from the
 * device (Law 9). [results] are ranked for [boost] (FEAT-PLACE-SEARCH v1.1.0), online and
 * offline alike (DOM-PLACES Invariant 5).
 */
data class SearchOutcome(
    val query: String,
    val results: List<Place>,
    val source: SearchSource,
    val attribution: String?,
    val notice: SearchNotice?,
    val boost: SearchBoost = SearchBoost.NONE,
)

/**
 * BC6 Places (DOM-PLACES §4; FEAT-PLACE-SEARCH §4). Every call returns: online through the
 * gateway, otherwise from the device. The caller's [near] point is coarsened before it leaves
 * the module (Law 5).
 */
interface PlacesApi {
    /**
     * Places matching [query] (at least 3 characters after trimming), biased towards [near] and
     * ranked for [boost] (ADR-0014). For WALK, [walkFrom] is the last fix already held, else
     * null for [near]; it is used on the device only and never sent.
     */
    suspend fun search(query: String, near: LatLng?, boost: SearchBoost = SearchBoost.NONE, walkFrom: LatLng? = null): SearchOutcome

    /** The place at [at], or null if none is known or the gateway cannot be reached. */
    suspend fun reverse(at: LatLng): Place?
}
