package io.github.vedantjoshi23.kairos

import io.github.vedantjoshi23.kairos.feature.map.ui.chromeHiddenBehindSheet
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Bug 18: a tablet's width-capped arm sheet must not leave the pin card, rail or chips showing beside it. */
class SheetChromeTest {
    @Test fun noSheetLeavesTheChromeShowing() = assertFalse(chromeHiddenBehindSheet(0))

    @Test fun anySheetHidesTheChromeWhetherHalfOrFullHeight() {
        assertTrue(chromeHiddenBehindSheet(700))
        assertTrue(chromeHiddenBehindSheet(1_500))
    }
}
