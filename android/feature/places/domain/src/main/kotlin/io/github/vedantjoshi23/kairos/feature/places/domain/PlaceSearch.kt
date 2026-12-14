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

/** BC6's way out to BC10, over HTTP only (ARCH-SYSTEM §4). [bias] arrives already coarsened. */
interface PlacesPort {
    suspend fun search(query: String, bias: LatLng?, limit: Int): PlacesAnswer<List<Place>>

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
 * [PlacesApi] (FEAT-PLACE-SEARCH v1.1.0): online through the gateway with a coarsened bias;
 * when it is offline, throttled or failing, the device's results with a notice (§3, §7). Both
 * are ranked for the commute mode by [ModeRanker] (ADR-0014).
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
        return when (val answer = port.search(q, near?.let(Coarse::bias), limit)) {
            is PlacesAnswer.Ok -> SearchOutcome(q, rank(answer.value), SearchSource.ONLINE, answer.attribution, null, boost)
            PlacesAnswer.Offline -> SearchOutcome(q, rank(offline.search(q)), SearchSource.OFFLINE, null, SearchNotice.OFFLINE, boost)
            PlacesAnswer.Unavailable -> SearchOutcome(q, rank(offline.search(q)), SearchSource.OFFLINE, null, SearchNotice.UNAVAILABLE, boost)
        }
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
