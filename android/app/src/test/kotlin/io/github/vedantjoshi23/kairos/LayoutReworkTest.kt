package io.github.vedantjoshi23.kairos

import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.map.ui.TopRowFit
import io.github.vedantjoshi23.kairos.feature.places.api.Place
import io.github.vedantjoshi23.kairos.feature.routing.api.RouteMode
import io.github.vedantjoshi23.kairos.feature.routing.api.RoutePreview
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopPrompt
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopState
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import io.github.vedantjoshi23.kairos.feature.trip.ui.TripStopView
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The layout rework's words and display rules: search bar, trip widget, search rows (B3) and the preview headline (B2). */
class LayoutReworkTest {
    private val a = LatLng(21.6264, 73.0152)
    private val b = LatLng(21.6300, 73.0200)

    @Test fun theSearchBarPlaceholderFollowsTheMode() {
        assertEquals("Search stations and places", SearchCopy.placeholder(TravelMode.RAIL))
        assertEquals("Search stops and places", SearchCopy.placeholder(TravelMode.ROAD))
        assertEquals("Search places", SearchCopy.placeholder(TravelMode.WALK))
        assertEquals("Search places", SearchCopy.placeholder(TravelMode.CYCLE))
        assertEquals("Search places", SearchCopy.placeholder(null))
    }

    @Test fun aNarrowSearchBarShowsShortWordsBesideTheStylePill() {
        assertEquals("Search stations and places", SearchCopy.shown(TravelMode.RAIL, fullFits = true))
        assertEquals("Search", SearchCopy.shown(TravelMode.RAIL, fullFits = false))
        assertEquals("Search places", SearchCopy.shown(null, fullFits = true))
    }

    @Test fun theStylePillSharesTheTopRowAndDropsToItsOwnRowWhenItCannotFit() {
        // A 411 dp phone: 379 dp of row; the pill keeps its name beside a compact search bar.
        assertFalse(TopRowFit.stacked(379f, 1f))
        assertEquals(170.55f, TopRowFit.pillMaxDp(379f, stacked = false), 0.01f)
        // Landscape: capped at 220 dp.
        assertEquals(220f, TopRowFit.pillMaxDp(800f, stacked = false))
        // Narrow screens and large fonts: its own row under the search bar.
        assertTrue(TopRowFit.stacked(300f, 1f))
        assertTrue(TopRowFit.stacked(379f, 2f))
        assertEquals(265.3f, TopRowFit.pillMaxDp(379f, stacked = true), 0.01f)
        // Never narrower than a pill.
        assertEquals(TopRowFit.PILL_MIN_DP, TopRowFit.pillMaxDp(150f, stacked = false))
    }

    @Test fun theCollapsedWidgetShowsDistanceAndNextAlarmWithoutAnEta() {
        val text = TripWidgetText.single("Ankleshwar", 4_300.0, CardAlarms(listOf(2_000.0)))
        assertEquals("Ankleshwar", text.title)
        assertEquals("4.3 km to go · Next alarm at 2 km · rings in about 2.3 km", text.detail)
        assertTrue(text.description.startsWith("Trip active. Ankleshwar."))
        assertFalse(text.detail.contains("min"))
        assertEquals("Waiting for location… · Next alarm at 2 km", TripWidgetText.single("X", null, CardAlarms(listOf(2_000.0))).detail)
    }

    @Test fun theCollapsedErrandWidgetNamesTheNextStop() {
        val stops = listOf(stop("1", "Bakery", next = false, distanceM = 200.0), stop("2", "Chemist", next = true, distanceM = 850.0), stop("3", "Market", next = false, distanceM = null))
        val text = TripWidgetText.errand(stops)
        assertEquals("Next stop: Chemist", text.title)
        assertEquals("850 m in a straight line · stop 2 of 3", text.detail)
        assertEquals("Errand trip", TripWidgetText.errand(stops.map { it.copy(isNext = false) }).title)
    }

    @Test fun searchRowsCarryTheirCategoryAndAPlainPinOtherwise() {
        assertEquals(PlaceCategory.TRAIN, PlaceRows.category("railway", "station"))
        assertEquals(PlaceCategory.TRAIN, PlaceRows.category("railway", "platform"))
        assertEquals(PlaceCategory.TRAIN, PlaceRows.category("building", "train_station"))
        assertEquals(PlaceCategory.TRAM, PlaceRows.category("railway", "tram_stop"))
        assertEquals(PlaceCategory.SUBWAY, PlaceRows.category("railway", "subway_entrance"))
        assertEquals(PlaceCategory.BUS, PlaceRows.category("highway", "bus_stop"))
        assertEquals(PlaceCategory.BUS, PlaceRows.category("amenity", "bus_station"))
        assertEquals(PlaceCategory.PARKING, PlaceRows.category("amenity", "parking"))
        assertEquals(PlaceCategory.FUEL, PlaceRows.category("amenity", "fuel"))
        assertEquals(PlaceCategory.BIKE, PlaceRows.category("amenity", "bicycle_rental"))
        assertEquals(PlaceCategory.BIKE, PlaceRows.category("shop", "bicycle"))
        assertEquals(PlaceCategory.SHOP, PlaceRows.category("shop", "supermarket"))
        assertEquals(PlaceCategory.PIN, PlaceRows.category("highway", "service"))
        assertEquals(PlaceCategory.PIN, PlaceRows.category(null, null))
    }

    @Test fun identicalResultsShowOnceInTheirBestPosition() {
        val road1 = Place("Ankleshwar GIDC Road", "Ankleshwar, Gujarat", a, "highway", "primary")
        val road2 = Place("Ankleshwar GIDC Road ", "ankleshwar, gujarat", b, "highway", "secondary")
        val station = Place("Ankleshwar Junction", "Ankleshwar, Gujarat", b, "railway", "station")
        val otherTown = Place("Ankleshwar GIDC Road", "Bharuch, Gujarat", b)
        assertEquals(listOf(station, road1, otherTown), PlaceRows.dedupe(listOf(station, road1, road2, otherTown)))
    }

    /** Bug 9 (DIV-028): a station's stop positions and entrances read as one row, whatever their detail; a far one stays. */
    @Test fun sameNamedPlacesOfOneKindNearEachOtherShowOnce() {
        val station = Place("Andheri", "Andheri West, Mumbai", a, "railway", "station")
        val stop = Place("Andheri", "Mumbai", LatLng(a.lat + 0.001, a.lon), "railway", "stop")
        val entrance = Place("Andheri", "Andheri East, Mumbai", LatLng(a.lat, a.lon + 0.002), "railway", "station")
        val punjab = Place("Andheri", "Punjab", LatLng(30.9, 75.8), "railway", "station")
        assertEquals(listOf(station, punjab), PlaceRows.dedupe(listOf(station, stop, entrance, punjab)))
    }

    @Test fun sameNamedStationsSayWhatTheyAreAndWhereBeforeFallingBackToDistance() {
        val west = Place("Andheri", "Andheri West, Mumbai", a, "railway", "station")
        val east = Place("Andheri", "Andheri East, Mumbai", b, "railway", "station")
        val plain = Place("Andheri", null, b)
        val other = Place("Borivali", "Mumbai", b, "railway", "station")
        val lines = PlaceRows.secondaryLines(listOf(west, east, plain, other), null)
        assertEquals(listOf("Railway station · Andheri West, Mumbai", "Railway station · Andheri East, Mumbai", null, "Mumbai"), lines)
        // Rows that still read the same get their straight-line distance; the rest are left alone.
        val twin = Place("Andheri", "Andheri West, Mumbai", b, "railway", "station")
        val tied = PlaceRows.secondaryLines(listOf(west, twin, other), a)
        assertTrue(tied[0]!!.endsWith(" away") && tied[1]!!.endsWith(" away"))
        assertEquals("Mumbai", tied[2])
    }

    @Test fun sameNamedRowsDropTheStateAndCountryTheyAllShare() {
        val one = Place("Gaondevi Dongri", "Gaondevi Dongri, K/W Ward, Maharashtra, India", a, "railway", "station")
        val two = Place("Gaondevi Dongri", "Gaondevi Dongri, H/E Ward, Maharashtra, India", b, "railway", "station")
        val lines = PlaceRows.secondaryLines(listOf(one, two), null)
        assertEquals(listOf("Railway station · Gaondevi Dongri, K/W Ward", "Railway station · Gaondevi Dongri, H/E Ward"), lines)
        // A name that is alone keeps its whole detail, and one part always stays.
        assertEquals(listOf("Maharashtra, India"), PlaceRows.secondaryLines(listOf(Place("Solo", "Maharashtra, India", a)), null))
        assertEquals(listOf("Mumbai", "Mumbai"), PlaceRows.sharedTrimmed(listOf(Place("X", "Mumbai", a), Place("X", "Mumbai", b))))
    }

    @Test fun aStraightPreviewAddsOnlyItsLabelToThePinCard() {
        val rail = RoutePreview.Straight(listOf(a, b), 2_300.0, "Rail: straight line (no rail routing)")
        assertNull(RouteText.cardHeadline(rail))
        val road = RoutePreview.Road(listOf(a, b), 2_400.0, 600.0, RouteMode.WALK, "Walking route (estimate)", "OSRM", null)
        assertEquals(RouteText.headline(road), RouteText.cardHeadline(road))
    }

    private fun stop(id: String, name: String, next: Boolean, distanceM: Double?) =
        TripStopView(id, name, StopState.PENDING, null, emptyList(), distanceM, listOf(500.0), StopPrompt.NONE, next)
}
