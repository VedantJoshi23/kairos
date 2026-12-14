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
 * device (Law 9). [results] are ranked for [boost] (FEAT-PLACE-SEARCH v1.2.0), online and
 * offline alike (DOM-PLACES Invariant 5). [found] is the unboosted answer in provider order and
 * [extras] the gateway's boost-query results (ADR-0014), for [extrasFor] when the gateway ran
 * one, kept so that a mode change re-ranks in place (FEAT-COMMUTE-MODE §7).
 */
data class SearchOutcome(
    val query: String,
    val results: List<Place>,
    val source: SearchSource,
    val attribution: String?,
    val notice: SearchNotice?,
    val boost: SearchBoost = SearchBoost.NONE,
    val found: List<Place> = results,
    val extras: List<Place> = emptyList(),
    val extrasFor: SearchBoost? = null,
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

    /**
     * [outcome] ranked again for [boost] on the device, with no request (FEAT-COMMUTE-MODE §7:
     * the results re-rank in place when the mode changes). The old mode's boost-query extras are
     * dropped; [needsBoostQuery] says whether the query should be sent again for the new mode's.
     */
    fun rerank(outcome: SearchOutcome, boost: SearchBoost, walkFrom: LatLng?): SearchOutcome = outcome.copy(boost = boost)

    /**
     * True when [outcome] is an online answer whose mode has a boost query (Rail, Road, Cycle)
     * that it does not hold: the query is sent again for it (FEAT-COMMUTE-MODE §7).
     */
    fun needsBoostQuery(outcome: SearchOutcome): Boolean =
        outcome.source == SearchSource.ONLINE && outcome.boost in BOOST_QUERY_MODES && outcome.extrasFor != outcome.boost

    /** The place at [at], or null if none is known or the gateway cannot be reached. */
    suspend fun reverse(at: LatLng): Place?

    companion object {
        /** The modes the gateway runs a boost query for (FEAT-PROVIDER-GATEWAY v1.2.1 §3). */
        val BOOST_QUERY_MODES = setOf(SearchBoost.RAIL, SearchBoost.ROAD, SearchBoost.CYCLE)
    }
}
