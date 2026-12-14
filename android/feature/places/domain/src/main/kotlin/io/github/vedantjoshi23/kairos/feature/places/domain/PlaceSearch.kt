package io.github.vedantjoshi23.kairos.feature.places.domain

import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.places.api.Place
import io.github.vedantjoshi23.kairos.feature.places.api.PlacesApi
import io.github.vedantjoshi23.kairos.feature.places.api.SearchBoost
import io.github.vedantjoshi23.kairos.feature.places.api.SearchNotice
import io.github.vedantjoshi23.kairos.feature.places.api.SearchOutcome
import io.github.vedantjoshi23.kairos.feature.places.api.SearchSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import java.math.BigDecimal
import java.math.RoundingMode

/** The gateway's answer to one search or reverse request. */
sealed interface PlacesAnswer<out T> {
    data class Ok<T>(val value: T, val attribution: String?) : PlacesAnswer<T>

    /** 429 or 503, a timeout or an unreadable answer: try again later. */
    data object Unavailable : PlacesAnswer<Nothing>

    /** No network. */
    data object Offline : PlacesAnswer<Nothing>
}

/**
 * A boosted search's answer (ADR-0014): [primary] is the unboosted query in provider order and
 * [extras] the boost query's results; [boosted] is false, and [extras] empty, when the gateway
 * ran none, skipped it or it failed.
 */
data class FoundPlaces(val primary: List<Place>, val extras: List<Place> = emptyList(), val boosted: Boolean = false)

/** BC6's way out to BC10, over HTTP only (ARCH-SYSTEM §4). [bias] arrives already coarsened. */
interface PlacesPort {
    suspend fun search(query: String, bias: LatLng?, limit: Int): PlacesAnswer<List<Place>>

    /**
     * The search with the commute mode's [boost] (FEAT-PROVIDER-GATEWAY v1.2.1 §3): a category,
     * never a coordinate. A port without a boost query answers the primary search alone.
     */
    suspend fun searchBoosted(query: String, bias: LatLng?, limit: Int, boost: SearchBoost): PlacesAnswer<FoundPlaces> =
        when (val a = search(query, bias, limit)) {
            is PlacesAnswer.Ok -> PlacesAnswer.Ok(FoundPlaces(a.value), a.attribution)
            PlacesAnswer.Offline -> PlacesAnswer.Offline
            PlacesAnswer.Unavailable -> PlacesAnswer.Unavailable
        }

    suspend fun reverse(at: LatLng): PlacesAnswer<Place?>
}

/**
 * The on-device search (Law 9; FEAT-PLACE-SEARCH §3: the offline pack index and the Codex).
 * Neither exists yet (FEAT-OFFLINE-PACKS, FEAT-CODEX-PARKING), so [None] finds nothing and the
 * notice points to the long-press pin (DIV-011).
 */
fun interface OfflinePlaces {
    suspend fun search(query: String): List<Place>

    companion object {
        val None = OfflinePlaces { emptyList() }
    }
}

/** Law 5; ADR-0004 round 1: the location bias leaves the module rounded to 2 decimals (about 1 km). */
object Coarse {
    const val BIAS_DECIMALS = 2

    fun bias(p: LatLng): LatLng = LatLng(round(p.lat), round(p.lon))

    private fun round(v: Double): Double = BigDecimal.valueOf(v).setScale(BIAS_DECIMALS, RoundingMode.HALF_UP).toDouble()
}

/**
 * [PlacesApi] (FEAT-PLACE-SEARCH v1.2.0): online through the gateway with a coarsened bias and
 * the mode's boost query; when it is offline, throttled or failing, the device's results with a
 * notice (§3, §7). Both are ranked for the commute mode by [ModeRanker] (ADR-0014).
 */
class PlaceSearch(
    private val port: PlacesPort,
    private val offline: OfflinePlaces = OfflinePlaces.None,
    private val limit: Int = DEFAULT_LIMIT,
) : PlacesApi {
    override suspend fun search(query: String, near: LatLng?, boost: SearchBoost, walkFrom: LatLng?): SearchOutcome {
        val q = query.trim()
        if (q.length < MIN_CHARS) return SearchOutcome(q, emptyList(), SearchSource.OFFLINE, null, null, boost)
        // One ranker for both sources (DOM-PLACES Invariant 5). WALK's origin is the held fix, else
        // the caller's point; the precise origin stays on the device, only the bias is sent.
        val rank = { found: List<Place> -> ModeRanker.rank(found, boost, walkFrom ?: near) }
        return when (val answer = port.searchBoosted(q, near?.let(Coarse::bias), limit, boost)) {
            is PlacesAnswer.Ok -> {
                val (primary, extras, boosted) = answer.value
                val ranked = ModeRanker.rank(primary, boost, walkFrom ?: near, extras)
                SearchOutcome(q, ranked, SearchSource.ONLINE, answer.attribution, null, boost, primary, extras, boost.takeIf { boosted })
            }
            PlacesAnswer.Offline -> offline.search(q).let { SearchOutcome(q, rank(it), SearchSource.OFFLINE, null, SearchNotice.OFFLINE, boost, it) }
            PlacesAnswer.Unavailable -> offline.search(q).let { SearchOutcome(q, rank(it), SearchSource.OFFLINE, null, SearchNotice.UNAVAILABLE, boost, it) }
        }
    }

    /** A mode change re-ranks the held answer in place; the old mode's extras no longer apply. */
    override fun rerank(outcome: SearchOutcome, boost: SearchBoost, walkFrom: LatLng?): SearchOutcome {
        val extras = if (boost == outcome.extrasFor) outcome.extras else emptyList()
        return outcome.copy(results = ModeRanker.rank(outcome.found, boost, walkFrom, extras), boost = boost, extras = extras, extrasFor = outcome.extrasFor.takeIf { it == boost })
    }

    override suspend fun reverse(at: LatLng): Place? = (port.reverse(at) as? PlacesAnswer.Ok)?.value

    companion object {
        /** ADR-0004; FEAT-PLACE-SEARCH §3: typeahead waits for 3 characters and 300 ms of quiet. */
        const val MIN_CHARS = 3
        const val DEBOUNCE_MS = 300L
        const val DEFAULT_LIMIT = 8

        /**
         * Typeahead over [queries]: trimmed, de-duplicated, debounced; a newer query cancels the
         * search still running. Emits null while the query is shorter than [MIN_CHARS], so no
         * request is sent for it. [boost] and [walkFrom] are read when each search starts.
         */
        @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
        fun typeahead(
            queries: Flow<String>,
            near: () -> LatLng?,
            places: PlacesApi,
            boost: () -> SearchBoost = { SearchBoost.NONE },
            walkFrom: () -> LatLng? = { null },
        ): Flow<SearchOutcome?> = queries
            .map { it.trim() }
            .distinctUntilChanged()
            .debounce(DEBOUNCE_MS)
            .mapLatest { q -> if (q.length < MIN_CHARS) null else places.search(q, near(), boost(), walkFrom()) }
    }
}
