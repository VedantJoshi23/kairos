package io.github.vedantjoshi23.kairos

import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.map.platform.Overlay
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopPrompt
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopState
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Search stops through app/ (slice S1; FEAT-ERRAND-TRIP §2 "via app/" and §3 "Adding stops"): a
 * place picked during a trip opens the new-stop editor named after it; a searched place added to
 * a plan keeps its name; the picked place is drawn beside the trip's stops; and a stop that never
 * reaches the trip, or reaches it without all its alarms, is reported (Law 1).
 */
class SearchStopsTest {
    private val grocer = LatLng(19.0760, 72.8777)

    @Test fun addAsStopDuringATripOpensTheNewStopEditorNamedAfterThePlace() {
        val s = ErrandUiState()
        s.tripPlace = PickedPlace(grocer, "  Grocer A  ")
        s.addTripPlace()
        val sheet = assertIs<ErrandSheet.AddTripStop>(s.sheet)
        assertEquals("Grocer A", sheet.draft.name)
        assertEquals(grocer.lat, sheet.draft.lat)
        assertEquals(grocer.lon, sheet.draft.lon)
        // One alarm to start with (1-3 per stop); the editor runs pre-flight and R4 before it arms.
        assertEquals(1, sheet.draft.alarms.size)
        assertNull(s.tripPlace) // the card closes once the editor opens
    }

    @Test fun withNoPickedPlaceNothingOpens() {
        val s = ErrandUiState()
        s.addTripPlace()
        assertNull(s.sheet)
    }

    @Test fun aLongPlaceNameIsCutToTheStopNameLimit() {
        assertEquals(60, TripPlaceText.stopName("x".repeat(80)).length)
        assertEquals("", TripPlaceText.stopName("   "))
    }

    @Test fun aSearchedPlaceAddedToThePlanKeepsItsNameAndADroppedPinHasNone() {
        val s = ErrandUiState()
        s.addPin(grocer, "Pharmacy")
        assertEquals("Pharmacy", assertIs<ErrandSheet.EditPlanStop>(s.sheet).draft.name)
        s.addPin(grocer)
        assertEquals("", assertIs<ErrandSheet.EditPlanStop>(s.sheet).draft.name) // "Stop N" when shown
    }

    @Test fun thePickedPlaceIsDrawnDuringATripAndNeverWithoutOne() {
        val s = ErrandUiState()
        s.tripPlace = PickedPlace(grocer, "Grocer A")
        // The armed alarms' circles (UX-19) are drawn too; this is about the markers.
        val during = mapOverlays(null, trip(stop("A")), s, null).filter { it.kind != Overlay.Kind.RADIUS }
        assertEquals(listOf("stop-A", "picked-place"), during.map { it.id })
        assertEquals("Grocer A", during.last().label)
        val after = mapOverlays(null, null, s, null)
        assertTrue(after.none { it.id == "picked-place" })
    }

    @Test fun overlaysKeepTheirEarlierShape() {
        val s = ErrandUiState()
        val pin = mapOverlays(LatLng(19.0, 72.8), null, s, PickedPlace(grocer, "Dropped pin"))
        assertEquals(listOf(Overlay.Kind.ME, Overlay.Kind.DESTINATION), pin.map { it.kind })
        val single = mapOverlays(null, trip(stop("A")).copy(errand = false, label = "Home"), s, null).filter { it.kind != Overlay.Kind.RADIUS }
        assertEquals(listOf("destination"), single.map { it.id })
        assertEquals("Home", single.single().label)
    }

    @Test fun aStopCountsAsAddedOnlyWithAllItsAlarms() {
        val awaited = AwaitedStop("B", "Grocer A", alarms = 2)
        assertFalse(TripPlaceText.landed(awaited, listOf(stop("A"))))
        assertFalse(TripPlaceText.landed(awaited, listOf(stop("A"), stop("B", alarms = 1))))
        assertTrue(TripPlaceText.landed(awaited, listOf(stop("A"), stop("B", alarms = 2))))
    }

    @Test fun theFailureSaysTheAlarmIsNotSet() {
        assertEquals("Couldn't add Grocer A to the trip. Its alarm is not set. Try again.", TripPlaceText.notAdded("Grocer A"))
        assertEquals("Couldn't add the stop to the trip. Its alarm is not set. Try again.", TripPlaceText.notAdded(""))
        assertEquals("Add as stop 3", TripPlaceText.addLabel(3))
        assertEquals("Add Grocer A to this trip as stop 3", TripPlaceText.addDescription("Grocer A", 3))
    }

    @Test fun placesAreNeverPrintedInLogs() {
        assertFalse(PickedPlace(grocer, "Grocer A").toString().contains("Grocer"))
        assertFalse(AwaitedStop("B", "Grocer A", 1).toString().contains("Grocer"))
    }

    private fun stop(id: String, alarms: Int = 1) =
        TripService.Companion.StopStatus(id, id, grocer.lat, grocer.lon, StopState.PENDING, null, emptyList(), List(alarms) { 500.0 }, alarms, StopPrompt.NONE)

    private fun trip(vararg stops: TripService.Companion.StopStatus) = TripService.Companion.Status(
        lat = stops.first().lat,
        lon = stops.first().lon,
        label = "Errand",
        armedRadiiM = listOf(500.0),
        allRadiiM = listOf(500.0),
        mode = TravelMode.WALK,
        errand = true,
        stops = stops.toList(),
    )
}
