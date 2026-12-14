package io.github.vedantjoshi23.kairos.feature.places.domain

import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.places.api.Place
import io.github.vedantjoshi23.kairos.feature.places.api.SearchBoost
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** FEAT-PLACE-SEARCH v1.2.0 §3 tests; DOM-PLACES Invariants 4 and 5. Fixtures are shaped like M0's live answers (KC-238). */
class ModeRankerTest {
    private val here = LatLng(21.63, 73.00)

    private fun p(name: String, tag: String?, at: LatLng = here): Place {
        val (k, v) = tag?.split("=")?.let { it[0] to it[1] } ?: (null to null)
        return Place(name, null, at, k, v)
    }

    // "Ankleshwar" in provider order, plus a stop, a bike place and a Codex entry (no tag).
    private val town = p("Ankleshwar", "place=town")
    private val junction = p("Ankleshwar Junction", "railway=station")
    private val taluka = p("Ankleshwar Taluka", "boundary=administrative")
    private val road = p("GIDC Road", "highway=secondary")
    private val busStop = p("GIDC bus stop", "highway=bus_stop")
    private val halt = p("Udyog Nagar", "railway=halt")
    private val subway = p("Metro entrance", "railway=subway_entrance")
    private val parking = p("Station parking", "amenity=parking")
    private val rental = p("Bike rental", "amenity=bicycle_rental")
    private val bikeShop = p("Bike shop", "shop=bicycle")
    private val codex = p("My office", null)
    private val fixture = listOf(town, junction, taluka, road, busStop, halt, subway, parking, rental, bikeShop, codex)

    @Test fun eachBoostOrdersTheFixtureByTier() {
        val cases = mapOf(
            SearchBoost.RAIL to listOf(junction, halt, subway, town, taluka, road, busStop, parking, rental, bikeShop),
            SearchBoost.ROAD to listOf(busStop, parking, town, junction, taluka, road, halt, subway, rental, bikeShop),
            SearchBoost.CYCLE to listOf(rental, bikeShop, town, junction, taluka, road, busStop, halt, subway, parking),
            SearchBoost.NONE to fixture.take(ModeRanker.MAX_SHOWN),
        )
        for ((boost, expected) in cases) {
            assertEquals(expected, ModeRanker.rank(fixture, boost), "boost $boost")
        }
    }

    @Test fun tiersPerTableEntry() {
        val cases = listOf(
            Triple("railway=station", SearchBoost.RAIL, BoostTier.A),
            Triple("railway=halt", SearchBoost.RAIL, BoostTier.A),
            Triple("railway=tram_stop", SearchBoost.RAIL, BoostTier.A),
            Triple("railway=subway_entrance", SearchBoost.RAIL, BoostTier.B),
            Triple("railway=train_station_entrance", SearchBoost.RAIL, BoostTier.B),
            Triple("railway=platform", SearchBoost.RAIL, BoostTier.B),
            Triple("railway=stop", SearchBoost.RAIL, BoostTier.B),
            Triple("building=train_station", SearchBoost.RAIL, BoostTier.B),
            // v1.2.0: no public_transport entry (KC-238); BRTS stations come back as highway=service.
            Triple("public_transport=station", SearchBoost.RAIL, BoostTier.REST),
            Triple("public_transport=platform", SearchBoost.RAIL, BoostTier.REST),
            Triple("highway=service", SearchBoost.RAIL, BoostTier.REST),
            Triple("building=yes", SearchBoost.RAIL, BoostTier.REST),
            Triple("amenity=bus_station", SearchBoost.ROAD, BoostTier.A),
            Triple("highway=bus_stop", SearchBoost.ROAD, BoostTier.A),
            Triple("public_transport=station", SearchBoost.ROAD, BoostTier.REST),
            Triple("highway=service", SearchBoost.ROAD, BoostTier.REST),
            Triple("amenity=parking", SearchBoost.ROAD, BoostTier.B),
            Triple("amenity=fuel", SearchBoost.ROAD, BoostTier.B),
            Triple("amenity=taxi", SearchBoost.ROAD, BoostTier.B),
            Triple("railway=station", SearchBoost.ROAD, BoostTier.REST),
            Triple("railway=stop", SearchBoost.ROAD, BoostTier.REST),
            Triple("amenity=bicycle_rental", SearchBoost.CYCLE, BoostTier.A),
            Triple("amenity=bicycle_parking", SearchBoost.CYCLE, BoostTier.A),
            Triple("shop=bicycle", SearchBoost.CYCLE, BoostTier.B),
            Triple("amenity=bicycle_repair_station", SearchBoost.CYCLE, BoostTier.B),
            Triple("highway=cycleway", SearchBoost.CYCLE, BoostTier.REST),
            Triple("railway=station", SearchBoost.NONE, BoostTier.REST),
        )
        for ((tag, boost, tier) in cases) assertEquals(tier, ModeRanker.tier(p("x", tag), boost), "$tag for $boost")
        assertEquals(BoostTier.REST, ModeRanker.tier(codex, SearchBoost.RAIL), "a Codex entry is in no tier")
        assertEquals(BoostTier.REST, ModeRanker.tier(Place("half", null, here, "railway", null), SearchBoost.RAIL))
    }

    @Test fun stableWithinATierInProviderOrderThenExtras() {
        val s1 = p("Dadar", "railway=station")
        val s2 = p("Dadar east", "railway=station")
        val extra = p("Dadar west", "railway=station", LatLng(19.02, 72.84))
        val ranked = ModeRanker.rank(listOf(town, s1, road, s2), SearchBoost.RAIL, extras = listOf(extra))
        assertEquals(listOf(s1, s2, extra, town, road), ranked)
    }

    @Test fun neverAFilterEveryPrimaryResultIsKept() {
        for (boost in SearchBoost.entries) {
            val primary = fixture.take(8)
            val extras = List(6) { p("Extra station $it", "railway=station", LatLng(19.0 + it, 72.0)) }
            val ranked = ModeRanker.rank(primary, boost, here, extras)
            assertTrue(ranked.size <= ModeRanker.MAX_SHOWN, "at most 10 rows for $boost")
            assertEquals(primary.toSet(), ranked.filter { it in primary }.toSet(), "never a filter for $boost")
            assertEquals(primary.size, ranked.count { it in primary })
        }
    }

    @Test fun minimumThreeNonBoostedRowsSurviveTheCap() {
        val stations = List(12) { p("Station $it", "railway=station", LatLng(10.0 + it, 70.0)) }
        val others = listOf(town, taluka, road, p("Hospital", "amenity=hospital"))
        // Only the primary list is long enough to need cutting here: min(3, 4) others stay.
        val ranked = ModeRanker.rank(stations + others, SearchBoost.RAIL)
        assertEquals(ModeRanker.MAX_SHOWN, ranked.size)
        assertEquals(listOf(town, taluka, road), ranked.filter { it in others })
        assertEquals(stations.take(7), ranked.take(7))
        // Fewer others than three: all of them stay.
        val two = ModeRanker.rank(stations + listOf(town, road), SearchBoost.RAIL)
        assertEquals(listOf(town, road), two.takeLast(2))
        // No others: the boosted rows simply fill the list.
        assertEquals(stations.take(10), ModeRanker.rank(stations, SearchBoost.RAIL))
    }

    @Test fun extrasRepeatingAPrimaryResultAreDropped() {
        val again = junction.copy(position = LatLng(here.lat + 0.0001, here.lon))
        assertEquals(listOf(junction, town), ModeRanker.rank(listOf(town, junction), SearchBoost.RAIL, extras = listOf(again)))
    }

    // "Andheri" as the live gateway answered it (EVD-080; KC-241's watch item): one station and
    // many stop positions, platforms and a station building, all named "Andheri".
    private val andheri = LatLng(19.1197, 72.8464)

    private fun at(dLat: Double, dLon: Double) = LatLng(andheri.lat + dLat, andheri.lon + dLon)

    private val aStation = p("Andheri", "railway=station", andheri)
    private val aArea = p("Andheri", "landuse=commercial", at(-0.0034, 0.0002))
    private val aStops = List(5) { p("Andheri", "railway=stop", at(0.0002 * it - 0.0004, 0.0004 * it)) }
    private val aPlatform = p("Andheri", "railway=platform", at(-0.0002, 0.0003))
    private val aBuilding = p("Andheri", "building=train_station", at(0.0007, 0.0016))
    private val aWest = p("Andheri West", "place=suburb", at(0.0, -0.012))
    private val aEast = p("Andheri East", "place=suburb", at(0.0, 0.012))

    @Test fun railTierBStationRowsRankBehindTheStation() {
        val primary = listOf(aStation, aArea, aStops[0], aPlatform, aStops[1], aBuilding, aWest, aEast)
        val ranked = ModeRanker.rank(primary, SearchBoost.RAIL)
        assertEquals(listOf(aStation, aStops[0], aPlatform, aStops[1], aBuilding, aArea, aWest, aEast), ranked)
        assertEquals("Train stop", ModeRanker.label(aStops[0], SearchBoost.RAIL))
        assertEquals("Platform", ModeRanker.label(aPlatform, SearchBoost.RAIL))
        assertEquals("Station building", ModeRanker.label(aBuilding, SearchBoost.RAIL))
        // ROAD leaves every one of them in provider order.
        assertEquals(primary, ModeRanker.rank(primary, SearchBoost.ROAD))
    }

    @Test fun stopRowsFromTheBoostQueryCannotCrowdOutOtherResults() {
        // The primary answer holds the station and other places; the boost query (limit 5) comes
        // back as the same station's stop positions plus a second, distinct station.
        val metro = p("Andheri", "railway=station", at(0.0012, 0.0019)) // the metro station, about 240 m away
        val primary = listOf(aStation, aArea, aWest, aEast, p("Andheri Sports Complex", "leisure=sports_centre", at(0.01, -0.02)))
        val extras = aStops.take(3) + listOf(metro, aStops[3])
        val ranked = ModeRanker.rank(primary, SearchBoost.RAIL, extras = extras)
        // Stops that repeat a listed "Andheri" are dropped; a distinct tier-A station is kept.
        assertEquals(listOf(aStation, metro) + primary.drop(1), ranked)
        assertTrue(aStops.none { it in ranked })
        // An extra stop with a different name, or far away, is a different place and stays.
        val other = p("Chakala", "railway=stop", at(0.001, 0.01))
        val farAway = p("Andheri", "railway=stop", at(0.05, 0.0))
        assertEquals(listOf(aStation, other, farAway) + primary.drop(1), ModeRanker.rank(primary, SearchBoost.RAIL, extras = listOf(other, farAway)))
    }

    @Test fun stopRowsInAFullListLeaveTheMinimumThreeOthers() {
        // A list longer than 10 (an offline index, or a bigger limit) of mostly stop rows.
        val stops = List(9) { p("Andheri", "railway=stop", at(0.0001 * it, 0.0)) }
        val primary = listOf(aArea) + stops + listOf(aStation, aWest, aEast, p("Andheri Court", "amenity=courthouse", at(0.002, 0.0)))
        val ranked = ModeRanker.rank(primary, SearchBoost.RAIL)
        assertEquals(ModeRanker.MAX_SHOWN, ranked.size)
        assertEquals(aStation, ranked.first())
        assertEquals(listOf(aArea, aWest, aEast), ranked.takeLast(3), "min(3, n) others survive the stop rows")
        assertEquals(6, ranked.count { it.osmValue == "stop" })
        // Extras on top of that change nothing: they are cut first.
        assertEquals(ranked, ModeRanker.rank(primary, SearchBoost.RAIL, extras = List(5) { p("Elsewhere $it", "railway=station", at(it * 0.1, 0.5)) }))
    }

    @Test fun walkTiersByStraightLineDistanceFromTheHeldPosition() {
        val near = p("Near cafe", "amenity=cafe", LatLng(21.635, 73.0)) // about 0.6 km
        val edge = p("Edge cafe", "amenity=cafe", LatLng(21.6479, 73.0)) // about 1.99 km
        val far = p("Far cafe", "amenity=cafe", LatLng(21.70, 73.0)) // about 7.8 km
        val list = listOf(far, edge, near)
        assertEquals(listOf(edge, near, far), ModeRanker.rank(list, SearchBoost.WALK, here))
        // From somewhere else, a different order; with no origin, provider order.
        assertEquals(listOf(far, edge, near), ModeRanker.rank(list, SearchBoost.WALK, LatLng(21.70, 73.0)))
        assertEquals(list, ModeRanker.rank(list, SearchBoost.WALK, null))
        assertEquals("Within 2 km", ModeRanker.label(near, SearchBoost.WALK, here))
        assertNull(ModeRanker.label(far, SearchBoost.WALK, here))
    }

    @Test fun boostedRowsCarryATalkBackLabel() {
        assertEquals("Railway station", ModeRanker.label(junction, SearchBoost.RAIL))
        assertEquals("Subway entrance", ModeRanker.label(subway, SearchBoost.RAIL))
        assertEquals("Bus stop", ModeRanker.label(busStop, SearchBoost.ROAD))
        assertEquals("Parking", ModeRanker.label(parking, SearchBoost.ROAD))
        assertEquals("Bike rental", ModeRanker.label(rental, SearchBoost.CYCLE))
        assertEquals("Bike shop", ModeRanker.label(bikeShop, SearchBoost.CYCLE))
        assertNull(ModeRanker.label(junction, SearchBoost.NONE))
        assertNull(ModeRanker.label(town, SearchBoost.RAIL))
    }

    @Test fun onlineAndOfflineRankTheSameFixtureAlike() = runBlocking<Unit> {
        // DOM-PLACES Invariant 5: one ranker, whichever source answered.
        val online = PlaceSearch(FixedPort(PlacesAnswer.Ok(fixture, "Photon")))
        val offline = PlaceSearch(FixedPort(PlacesAnswer.Offline), offline = OfflinePlaces { fixture })
        for (boost in SearchBoost.entries) {
            val a = online.search("ankleshwar", here, boost, here)
            val b = offline.search("ankleshwar", here, boost, here)
            assertEquals(a.results, b.results, "parity for $boost")
            assertEquals(boost, a.boost)
            assertEquals(ModeRanker.rank(fixture, boost, here), a.results)
        }
    }

    @Test fun walkWithoutAHeldFixUsesTheCallersPoint() = runBlocking<Unit> {
        val near = p("Near cafe", "amenity=cafe", LatLng(21.635, 73.0))
        val far = p("Far cafe", "amenity=cafe", LatLng(21.70, 73.0))
        val search = PlaceSearch(FixedPort(PlacesAnswer.Ok(listOf(far, near), null)))
        assertEquals(listOf(near, far), search.search("cafe", here, SearchBoost.WALK).results)
    }

    @Test fun theBoostReachesThePortAndItsExtrasAreRanked() = runBlocking<Unit> {
        val extra = p("Dadar", "railway=station", LatLng(19.02, 72.84))
        val port = BoostPort(FoundPlaces(listOf(town, road), listOf(extra), boosted = true))
        val search = PlaceSearch(port)
        val out = search.search("dadar", here, SearchBoost.RAIL)
        assertEquals(SearchBoost.RAIL, port.boosts.single())
        assertEquals(listOf(extra, town, road), out.results)
        assertEquals(listOf(town, road), out.found)
        assertEquals(SearchBoost.RAIL, out.extrasFor)
        assertEquals(false, search.needsBoostQuery(out))
        // Skipped or failed at the gateway: the primary results are ranked alone.
        port.found = FoundPlaces(listOf(town, junction), boosted = false)
        val alone = search.search("ankleshwar", here, SearchBoost.RAIL)
        assertEquals(listOf(junction, town), alone.results)
        assertNull(alone.extrasFor)
    }

    @Test fun aModeChangeReRanksInPlaceWithoutARequest() = runBlocking<Unit> {
        // FEAT-COMMUTE-MODE §7: the results re-rank in place; the query is re-sent only for a boost query.
        val extra = p("Dadar", "railway=station", LatLng(19.02, 72.84))
        val port = BoostPort(FoundPlaces(listOf(town, busStop, junction), listOf(extra), boosted = true))
        val search = PlaceSearch(port)
        val rail = search.search("dadar", here, SearchBoost.RAIL)
        assertEquals(listOf(junction, extra, town, busStop), rail.results)
        val road = search.rerank(rail, SearchBoost.ROAD, here)
        assertEquals(listOf(busStop, town, junction), road.results, "the Rail extras leave with the Rail mode")
        assertEquals(SearchBoost.ROAD, road.boost)
        assertTrue(search.needsBoostQuery(road), "Road has a boost query the answer lacks")
        val walk = search.rerank(rail, SearchBoost.WALK, here)
        assertEquals(false, search.needsBoostQuery(walk), "Walk has no boost query")
        assertEquals(listOf(junction, town, busStop), search.rerank(road, SearchBoost.RAIL, here).results, "back to Rail: the primary answer, ranked")
        assertEquals(1, port.boosts.size, "re-ranking sent nothing")
        // Offline answers re-rank too and never ask for a boost query.
        val offline = PlaceSearch(FixedPort(PlacesAnswer.Offline), offline = OfflinePlaces { listOf(town, busStop) }).search("bus", here, SearchBoost.NONE)
        val offRoad = search.rerank(offline, SearchBoost.ROAD, here)
        assertEquals(listOf(busStop, town), offRoad.results)
        assertEquals(false, search.needsBoostQuery(offRoad))
    }

    private class BoostPort(var found: FoundPlaces) : PlacesPort {
        val boosts = mutableListOf<SearchBoost>()

        override suspend fun search(query: String, bias: LatLng?, limit: Int): PlacesAnswer<List<Place>> = PlacesAnswer.Ok(found.primary, null)

        override suspend fun searchBoosted(query: String, bias: LatLng?, limit: Int, boost: SearchBoost): PlacesAnswer<FoundPlaces> {
            boosts += boost
            return PlacesAnswer.Ok(found, "Photon")
        }

        override suspend fun reverse(at: LatLng): PlacesAnswer<Place?> = PlacesAnswer.Offline
    }

    private class FixedPort(val answer: PlacesAnswer<List<Place>>) : PlacesPort {
        override suspend fun search(query: String, bias: LatLng?, limit: Int) = answer

        override suspend fun reverse(at: LatLng): PlacesAnswer<Place?> = PlacesAnswer.Offline
    }
}
