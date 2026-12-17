package io.github.vedantjoshi23.kairos.feature.map.domain

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FitNeedTest {
    @Test fun insideAndCloseDoesNotMove() {
        assertFalse(FitNeed.needed(allInside = true, currentZoom = 15.0, targetZoom = 15.0))
        assertFalse(FitNeed.needed(allInside = true, currentZoom = 16.0, targetZoom = 15.0), "closer than the fit is fine")
        assertFalse(FitNeed.needed(allInside = true, currentZoom = 14.0, targetZoom = 15.0), "exactly one level wide is fine")
    }

    @Test fun aPointOutsideMoves() {
        assertTrue(FitNeed.needed(allInside = false, currentZoom = 15.0, targetZoom = 15.0))
        assertTrue(FitNeed.needed(allInside = false, currentZoom = 17.0, targetZoom = 15.0))
    }

    @Test fun aFrameMoreThanOneLevelTooWideMoves() {
        assertTrue(FitNeed.needed(allInside = true, currentZoom = 13.9, targetZoom = 15.0))
    }
}
