package io.github.vedantjoshi23.kairos

import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.location.api.LocationAccess
import io.github.vedantjoshi23.kairos.feature.map.platform.Overlay
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopPrompt
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopState
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import io.github.vedantjoshi23.kairos.feature.trip.platform.TripService
import io.github.vedantjoshi23.kairos.feature.trip.ui.PreviewRing
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** UX-17 (location states), the accuracy halo (P1-10) and UX-19 (radius preview): the rules, off the device. */
class MapStatesTest {
    private val granted = LocationAccess(disclosureRecorded = true, permissionGranted = true, precise = true, systemLocationOn = true, fixSourceAvailable = true)
    private val here = LatLng(19.0760, 72.8777)

    private fun state(
        access: LocationAccess = granted,
        consent: ConsentStanding = ConsentStanding.IN_FORCE,
        locating: Boolean = false,
        ageMs: Long? = 5_000,
        onTrip: Boolean = false,
    ) = LocationStates.of(access, consent, locating, ageMs, onTrip)

    @Test fun aFirstTimeUserWithNoPermissionIsNeverNagged() {
        assertEquals(LocationState.OK, state(granted.copy(permissionGranted = false, precise = false), consent = ConsentStanding.NEVER_ASKED, ageMs = null))
    }

    @Test fun afterADeclineOrARevokeTheChipOffersTheWayBack() {
        assertEquals(LocationState.NO_PERMISSION, state(granted.copy(permissionGranted = false, precise = false), consent = ConsentStanding.IN_FORCE, ageMs = null))
    }

    @Test fun aDeclinedConsentWithThePermissionStillGrantedIsLocationOff() {
        // DIV-027 / s10: the Android permission is granted, but the user declined the disclosure.
        assertEquals(LocationState.NO_PERMISSION, state(consent = ConsentStanding.LAPSED))
    }

    @Test fun aWithdrawnConsentWithThePermissionStillGrantedIsLocationOff() {
        assertEquals(LocationState.NO_PERMISSION, state(consent = ConsentStanding.LAPSED, ageMs = null, onTrip = true))
        assertEquals(LocationState.NO_PERMISSION, state(granted.copy(precise = false), consent = ConsentStanding.LAPSED))
    }

    @Test fun neverAskedStaysQuietEvenWithoutConsent() {
        assertEquals(LocationState.OK, state(consent = ConsentStanding.NEVER_ASKED))
    }

    @Test fun approximateOnlyIsSaidBeforeAnythingElseOncePermissionIsGiven() {
        assertEquals(LocationState.APPROXIMATE_ONLY, state(granted.copy(precise = false), locating = true))
    }

    @Test fun waitingCoversALocateInFlightAndATripWithNoFixYet() {
        assertEquals(LocationState.WAITING, state(locating = true, ageMs = null))
        assertEquals(LocationState.WAITING, state(onTrip = true, ageMs = null))
        assertEquals(LocationState.OK, state(onTrip = false, ageMs = null))
    }

    @Test fun staleIsSoonerOnATripThanOff() {
        assertEquals(LocationState.OK, state(onTrip = true, ageMs = LocationStates.STALE_ON_TRIP_MS))
        assertEquals(LocationState.STALE, state(onTrip = true, ageMs = LocationStates.STALE_ON_TRIP_MS + 1))
        assertEquals(LocationState.OK, state(onTrip = false, ageMs = LocationStates.STALE_ON_TRIP_MS + 1))
        assertEquals(LocationState.STALE, state(onTrip = false, ageMs = LocationStates.STALE_IDLE_MS + 1))
    }

    @Test fun theHaloIsTheFixAccuracyAndNeedsAFixAndAnAccuracy() {
        val halo = MapCircles.halo(here, 35.0).single()
        assertEquals(Overlay.Kind.ACCURACY, halo.kind)
        assertEquals(35.0, halo.radiusM)
        assertTrue(MapCircles.halo(null, 35.0).isEmpty())
        assertTrue(MapCircles.halo(here, null).isEmpty())
        assertTrue(MapCircles.halo(here, 0.0).isEmpty())
    }

    @Test fun anOpenFormsCirclesAreStrongAndLabelledInOrder() {
        val rings = MapCircles.radii(listOf(PreviewRing(here.lat, here.lon, listOf(10_000.0, 2_000.0))), null)
        assertEquals(listOf("1 · 10 km", "2 · 2 km"), rings.map { it.label })
        assertTrue(rings.all { it.kind == Overlay.Kind.RADIUS && it.alpha == MapCircles.FORM_ALPHA })
        assertEquals(listOf(10_000.0, 2_000.0), rings.map { it.radiusM })
        assertEquals(2, rings.map { it.id }.toSet().size)
    }

    @Test fun aRunningTripShowsItsArmedAlarmsQuietlyAndAFormReplacesThem() {
        val trip = trip(stop("A", listOf(5_000.0)), stop("B", emptyList()))
        val quiet = MapCircles.radii(emptyList(), trip)
        assertEquals(1, quiet.size)
        assertEquals(MapCircles.TRIP_ALPHA, quiet.single().alpha)
        val form = MapCircles.radii(listOf(PreviewRing(here.lat, here.lon, listOf(1_000.0))), trip)
        assertEquals(listOf(1_000.0), form.map { it.radiusM })
        assertTrue(MapCircles.radii(emptyList(), null).isEmpty())
    }

    @Test fun noPositionOrRadiusReachesAToString() {
        assertTrue(!PreviewRing(here.lat, here.lon, listOf(5_000.0)).toString().contains("19."))
    }

    private fun stop(id: String, radii: List<Double>) =
        TripService.Companion.StopStatus(id, id, here.lat, here.lon, StopState.PENDING, null, emptyList(), radii, radii.size, StopPrompt.NONE)

    private fun trip(vararg stops: TripService.Companion.StopStatus) = TripService.Companion.Status(
        lat = here.lat,
        lon = here.lon,
        label = "Home",
        armedRadiiM = stops.flatMap { it.armedRadiiM },
        allRadiiM = stops.flatMap { it.armedRadiiM },
        mode = TravelMode.WALK,
        stops = stops.toList(),
    )
}
