package io.github.vedantjoshi23.kairos.feature.trip.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class DistanceFormatTest {
    @Test
    fun remainingUnderOneKmIsMetresRoundedToTen() {
        assertEquals("850 m", DistanceFormat.remaining(847.0))
        assertEquals("0 m", DistanceFormat.remaining(3.0))
        assertEquals("990 m", DistanceFormat.remaining(994.0))
    }

    @Test
    fun remainingOneToTenKmHasOneDecimal() {
        assertEquals("1.0 km", DistanceFormat.remaining(996.0))
        assertEquals("4.3 km", DistanceFormat.remaining(4_321.0))
        assertEquals("9.9 km", DistanceFormat.remaining(9_940.0))
    }

    @Test
    fun remainingTenKmAndOverIsWholeKm() {
        assertEquals("10 km", DistanceFormat.remaining(9_960.0))
        assertEquals("24 km", DistanceFormat.remaining(24_400.0))
        assertEquals("12 km", DistanceFormat.remaining(12_400.0))
    }

    @Test
    fun radiusTrimsTrailingZeros() {
        assertEquals("800 m", DistanceFormat.radius(800.0))
        assertEquals("200 m", DistanceFormat.radius(200.0))
        assertEquals("10 km", DistanceFormat.radius(10_000.0))
        assertEquals("2.5 km", DistanceFormat.radius(2_500.0))
        assertEquals("1.25 km", DistanceFormat.radius(1_250.0))
        assertEquals("50 km", DistanceFormat.radius(50_000.0))
    }
}
