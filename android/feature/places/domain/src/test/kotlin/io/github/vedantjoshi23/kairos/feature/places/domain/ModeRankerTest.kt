package io.github.vedantjoshi23.kairos.feature.places.domain

import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.places.api.Place
import io.github.vedantjoshi23.kairos.feature.places.api.SearchBoost
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** FEAT-PLACE-SEARCH v1.1.0 §3 tests; DOM-PLACES Invariants 4 and 5. Fixtures are shaped like M0's live answers (KC-238). */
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
            Triple("public_transport=station", SearchBoost.RAIL, BoostTier.B),
            Triple("public_transport=platform", SearchBoost.RAIL, BoostTier.B),
            Triple("railway=platform", SearchBoost.RAIL, BoostTier.REST),
            Triple("amenity=bus_station", SearchBoost.ROAD, BoostTier.A),
            Triple("highway=bus_stop", SearchBoost.ROAD, BoostTier.A),
            Triple("public_transport=station", SearchBoost.ROAD, BoostTier.B),
            Triple("amenity=fuel", SearchBoost.ROAD, BoostTier.B),
            Triple("amenity=taxi", SearchBoost.ROAD, BoostTier.B),
            Triple("railway=station", SearchBoost.ROAD, BoostTier.REST),
            Triple("amenity=bicycle_parking", SearchBoost.CYCLE, BoostTier.A),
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

    private class FixedPort(val answer: PlacesAnswer<List<Place>>) : PlacesPort {
        override suspend fun search(query: String, bias: LatLng?, limit: Int) = answer

        override suspend fun reverse(at: LatLng): PlacesAnswer<Place?> = PlacesAnswer.Offline
    }
}
