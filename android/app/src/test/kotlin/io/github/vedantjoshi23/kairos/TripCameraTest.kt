package io.github.vedantjoshi23.kairos

import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import io.github.vedantjoshi23.kairos.feature.map.platform.CameraRequest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** DIV-032 T2 and T5: the trip follow-fit and the guidance hand-over. */
class TripCameraTest {
    private val you = LatLng(52.52, 13.40)
    private val stop = LatLng(52.60, 13.50)

    @Test fun guidanceWins() {
        val g = CameraRequest.Follow(52.52, 13.40, 90.0, 16.0)
        assertEquals(g, TripCamera.request(you, stop, g, force = false))
        assertEquals(g, TripCamera.request(you, null, g, force = true))
    }

    @Test fun withAStopItIsACappedFitOfBothPoints() {
        val r = TripCamera.request(you, stop, null, force = false) as CameraRequest.Fit
        assertEquals(listOf(52.52 to 13.40, 52.60 to 13.50), r.points)
        assertEquals(16.0, r.maxZoom)
        assertTrue(r.onlyIfNeeded)
    }

    @Test fun forceClearsOnlyIfNeeded() {
        val r = TripCamera.request(you, stop, null, force = true) as CameraRequest.Fit
        assertFalse(r.onlyIfNeeded)
        assertEquals(16.0, r.maxZoom)
    }

    @Test fun withNoStopItCentresOnYou() {
        val r = TripCamera.request(you, null, null, force = false) as CameraRequest.Center
        assertEquals(13.0, r.minZoom)
        assertEquals(52.52, r.lat)
    }

    @Test fun startFitSettlesAndFrames() {
        val r = TripCamera.fit(you, stop, force = true, settle = true)
        assertTrue(r.settle)
        assertFalse(r.onlyIfNeeded)
    }

    @Test fun guidanceStartingDuringATripFollowsEvenAfterAPan() {
        assertTrue(followAfterGuidance(running = true, tripActive = true, following = false))
        assertTrue(followAfterGuidance(running = true, tripActive = true, following = true))
    }

    @Test fun otherwiseFollowingStands() {
        assertFalse(followAfterGuidance(running = false, tripActive = true, following = false))
        assertTrue(followAfterGuidance(running = false, tripActive = true, following = true))
        assertFalse(followAfterGuidance(running = true, tripActive = false, following = false))
    }
}
