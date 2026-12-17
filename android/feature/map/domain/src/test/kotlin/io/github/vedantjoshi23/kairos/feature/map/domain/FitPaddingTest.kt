package io.github.vedantjoshi23.kairos.feature.map.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Bug 16: the route preview's fit padding is proportional to the visible area and keeps a minimum box. */
class FitPaddingTest {
    private fun boxH(h: Int, i: FitInsets) = h - i.top - i.bottom
    private fun boxW(w: Int, i: FitInsets) = w - i.left - i.right

    @Test fun aPhoneKeepsTheFamiliarPaddingCap() {
        val i = FitPadding.compute(1080, 2200, topPx = 200.0, bottomPx = 600.0, reserveBottomPx = 0, density = 3f)
        assertTrue(i.left in 36..192) // 12 dp to 64 dp at 3x
        assertEquals(i.left, i.right)
        assertTrue(i.left <= (64 * 3))
    }

    @Test fun aWideShortViewportStillLeavesAUsableBox() {
        // A 4:3 inner screen with a big form card: the old 64 dp on every side plus the chrome left almost nothing.
        val w = 2200
        val h = 1800
        val i = FitPadding.compute(w, h, topPx = 300.0, bottomPx = 1000.0, reserveBottomPx = 0, density = 2.6f)
        assertTrue(boxH(h, i) >= h * FitPadding.MIN_BOX_FRACTION - 1, "height box " + boxH(h, i))
        assertTrue(boxW(w, i) >= w * 0.8, "width box " + boxW(w, i))
    }

    @Test fun paddingNeverEatsTheBoxEvenWithHugeChrome() {
        val h = 1000
        val i = FitPadding.compute(2000, h, topPx = 900.0, bottomPx = 900.0, reserveBottomPx = 900, density = 3f)
        assertTrue(boxH(h, i) >= h * FitPadding.MIN_BOX_FRACTION - 1)
        assertTrue(i.top >= 0 && i.bottom >= 0 && i.left >= 0)
    }

    @Test fun theReserveIsHalfTheHeightAtMost() {
        val h = 1000
        val i = FitPadding.compute(1000, h, topPx = 0.0, bottomPx = 0.0, reserveBottomPx = 5000, density = 1f)
        assertTrue(i.bottom <= h * 0.5 + 64)
    }

    @Test fun paddingIsProportionalToTheVisibleArea() {
        val small = FitPadding.compute(600, 800, 0.0, 0.0, 0, 1f)
        val big = FitPadding.compute(1200, 1600, 0.0, 0.0, 0, 1f)
        assertTrue(small.left < big.left || big.left == 64)
        assertTrue(small.left >= 12)
    }

    @Test fun anUnmeasuredMapGivesNoPadding() {
        assertEquals(FitInsets(0, 0, 0, 0), FitPadding.compute(0, 0, 10.0, 10.0, 0, 2f))
    }
}
