package io.github.vedantjoshi23.kairos.feature.map.domain

import io.github.vedantjoshi23.kairos.core.kernel.Geo
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GeoCircleTest {
    private val centre = LatLng(19.0760, 72.8777)

    @Test fun everyPointIsTheRadiusFromTheCentreAndTheRingCloses() {
        for (radius in listOf(50.0, 800.0, 10_000.0, 50_000.0)) {
            val ring = GeoCircle.ring(centre.lat, centre.lon, radius)
            assertEquals(GeoCircle.STEPS + 1, ring.size)
            assertEquals(ring.first(), ring.last())
            ring.forEach { (lat, lon) -> assertTrue(abs(Geo.distanceMeters(centre, LatLng(lat, lon)) - radius) < radius * 0.001 + 0.01) }
        }
    }

    @Test fun theRingStartsDueNorthAndNorthIsThatPoint() {
        val ring = GeoCircle.ring(centre.lat, centre.lon, 10_000.0)
        assertEquals(centre.lon, ring.first().second, 1e-9)
        assertTrue(ring.first().first > centre.lat)
        assertEquals(ring.first(), GeoCircle.north(centre.lat, centre.lon, 10_000.0))
    }

    @Test fun theRadiusIsClamped() {
        val tiny = GeoCircle.ring(centre.lat, centre.lon, -5.0)
        assertTrue(Geo.distanceMeters(centre, LatLng(tiny[1].first, tiny[1].second)) < 2.0)
        val huge = GeoCircle.ring(centre.lat, centre.lon, 1e9)
        assertTrue(Geo.distanceMeters(centre, LatLng(huge[1].first, huge[1].second)) < 1_100_000.0)
    }

    @Test fun nearTheDateLineAndPolesStayInRange() {
        for ((lat, lon) in listOf(0.0 to 179.99, 0.0 to -179.99, 89.99 to 10.0, -89.99 to 10.0)) {
            GeoCircle.ring(lat, lon, 50_000.0).forEach { (la, lo) ->
                assertTrue(la in -90.0..90.0)
                assertTrue(lo in -180.0..180.0)
            }
        }
    }
}
