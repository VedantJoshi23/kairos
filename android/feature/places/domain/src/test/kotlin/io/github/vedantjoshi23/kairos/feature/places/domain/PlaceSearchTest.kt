package io.github.vedantjoshi23.kairos.feature.places.domain

import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.places.api.Place
import io.github.vedantjoshi23.kairos.feature.places.api.SearchBoost
import io.github.vedantjoshi23.kairos.feature.places.api.SearchNotice
import io.github.vedantjoshi23.kairos.feature.places.api.SearchOutcome
import io.github.vedantjoshi23.kairos.feature.places.api.SearchSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlaceSearchTest {
    private val cafe = Place("Cafe", "Delhi", LatLng(28.63, 77.22), "amenity", "cafe")
    private val pinned = Place("Pinned cafe", null, LatLng(1.0, 2.0))

    private class FakePort(var answer: PlacesAnswer<List<Place>>, var reverseAnswer: PlacesAnswer<Place?> = PlacesAnswer.Offline) : PlacesPort {
        val queries = mutableListOf<Pair<String, LatLng?>>()

        override suspend fun search(query: String, bias: LatLng?, limit: Int): PlacesAnswer<List<Place>> {
            queries += query to bias
            return answer
        }

        override suspend fun reverse(at: LatLng): PlacesAnswer<Place?> = reverseAnswer
    }

    @Test fun onlineResultsCarryAttributionAndTheBiasIsCoarsened() = runBlocking<Unit> {
        val port = FakePort(PlacesAnswer.Ok(listOf(cafe), "Search by Photon"))
        val out = PlaceSearch(port).search("  cafe ", LatLng(28.613912, 77.209023))
        assertEquals(SearchOutcome("cafe", listOf(cafe), SearchSource.ONLINE, "Search by Photon", null), out)
        // Law 5: the bias leaves the module coarsened to about 1 km.
        assertEquals("cafe" to LatLng(28.61, 77.21), port.queries.single())
    }

    /** Bug 21: with no travel mode chosen the same coarsened bias goes out as in Rail; only the boost differs. */
    @Test fun theBiasIsTheSameWithoutAModeAsInRail() = runBlocking<Unit> {
        val port = FakePort(PlacesAnswer.Ok(listOf(cafe), "Search by Photon"))
        val search = PlaceSearch(port)
        search.search("cafe", LatLng(52.5200, 13.4050), SearchBoost.NONE)
        search.search("cafe", LatLng(52.5200, 13.4050), SearchBoost.RAIL)
        assertEquals(2, port.queries.size)
        assertEquals(LatLng(52.52, 13.41), port.queries[0].second)
        assertEquals(port.queries[0], port.queries[1])
    }

    @Test fun noBiasWithoutAPosition() = runBlocking<Unit> {
        val port = FakePort(PlacesAnswer.Ok(emptyList(), null))
        PlaceSearch(port).search("cafe", null)
        assertNull(port.queries.single().second)
    }

    @Test fun shortQueriesSendNothing() = runBlocking<Unit> {
        val port = FakePort(PlacesAnswer.Ok(listOf(cafe), null))
        val out = PlaceSearch(port).search(" ca ", null)
        assertTrue(out.results.isEmpty())
        assertNull(out.notice)
        assertTrue(port.queries.isEmpty())
    }

    @Test fun offlineAndThrottledFallBackToTheDevice() = runBlocking<Unit> {
        // Law 9; FEAT-PLACE-SEARCH §3, §7: a 429 or no network degrades to offline results.
        val device = OfflinePlaces { q -> if (q == "cafe") listOf(pinned) else emptyList() }
        val offline = PlaceSearch(FakePort(PlacesAnswer.Offline), device).search("cafe", null)
        assertEquals(SearchOutcome("cafe", listOf(pinned), SearchSource.OFFLINE, null, SearchNotice.OFFLINE), offline)
        val busy = PlaceSearch(FakePort(PlacesAnswer.Unavailable), device).search("cafe", null)
        assertEquals(SearchNotice.UNAVAILABLE, busy.notice)
        assertEquals(listOf(pinned), busy.results)
        assertTrue(PlaceSearch(FakePort(PlacesAnswer.Offline)).search("cafe", null).results.isEmpty())
    }

    @Test fun reverseIsThePlaceOrNull() = runBlocking<Unit> {
        val port = FakePort(PlacesAnswer.Offline, PlacesAnswer.Ok(cafe, "Photon"))
        assertEquals(cafe, PlaceSearch(port).reverse(LatLng(1.0, 2.0)))
        port.reverseAnswer = PlacesAnswer.Unavailable
        assertNull(PlaceSearch(port).reverse(LatLng(1.0, 2.0)))
    }

    @Test fun coarseningRoundsHalfUp() {
        assertEquals(LatLng(-33.87, 151.21), Coarse.bias(LatLng(-33.8688, 151.2093)))
        assertEquals(LatLng(0.01, 0.0), Coarse.bias(LatLng(0.005, 0.004)))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun typeaheadDebouncesAndSkipsShortQueries() = runTest {
        // ADR-0004: at least 300 ms of quiet and 3 characters before a request.
        val port = FakePort(PlacesAnswer.Ok(listOf(cafe), null))
        val places = PlaceSearch(port)
        val typed = MutableSharedFlow<String>()
        val out = mutableListOf<SearchOutcome?>()
        val job = launch { PlaceSearch.typeahead(typed, { LatLng(28.613912, 77.209023) }, places).toList(out) }
        advanceUntilIdle()
        typed.emit("c")
        typed.emit("ca")
        advanceTimeBy(350)
        typed.emit("caf")
        advanceTimeBy(100)
        typed.emit("cafe")
        advanceTimeBy(100)
        typed.emit("cafe ")
        advanceTimeBy(350)
        job.cancel()
        assertEquals(listOf("cafe"), port.queries.map { it.first })
        assertEquals(LatLng(28.61, 77.21), port.queries.single().second)
        assertEquals(listOf(null, "cafe"), out.map { it?.query })
    }
}
