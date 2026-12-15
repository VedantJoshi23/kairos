package io.github.vedantjoshi23.kairos

import io.github.vedantjoshi23.kairos.feature.trip.ui.EditCarry
import io.github.vedantjoshi23.kairos.feature.trip.ui.EditableAlarm
import io.github.vedantjoshi23.kairos.feature.trip.ui.EditableStop
import io.github.vedantjoshi23.kairos.feature.trip.ui.PreviewRing
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** UX-19 (KC-285) and DIV-025 item 5: the camera framing, the compact form's size and the stale-sheet reload. */
class FormCameraTest {
    private val ring = PreviewRing(19.0, 72.8, listOf(1_000.0, 10_000.0))

    @Test fun theLargestCircleOfEachRingDecidesTheFraming() {
        val largest = CircleFraming.largest(listOf(ring, PreviewRing(20.0, 73.0, emptyList()), PreviewRing(21.0, 74.0, listOf(300.0))))
        assertEquals(listOf(10_000.0, 300.0), largest.map { it.radiusM })
    }

    @Test fun fourPointsLieOnTheLargestCircleNorthSouthEastWest() {
        val pts = CircleFraming.points(listOf(ring))
        assertEquals(4, pts.size)
        val n = pts[0]
        val s = pts[1]
        val e = pts[2]
        val w = pts[3]
        assertEquals(19.0 + 10_000.0 / 111_195.0, n.first, 1e-9)
        assertEquals(19.0 - 10_000.0 / 111_195.0, s.first, 1e-9)
        assertTrue(e.second > 72.8 && w.second < 72.8)
        assertEquals(e.second - 72.8, 72.8 - w.second, 1e-9)
    }

    @Test fun framingIsRedoneForANewOrResizedCircleOnly() {
        val a = CircleFraming.largest(listOf(ring))
        assertFalse(CircleFraming.changed(a, CircleFraming.largest(listOf(ring.copy(radiiM = listOf(10_000.0, 500.0))))))
        assertTrue(CircleFraming.changed(a, CircleFraming.largest(listOf(ring.copy(radiiM = listOf(20_000.0))))))
        assertTrue(CircleFraming.changed(emptyList(), a))
        assertTrue(CircleFraming.changed(a, CircleFraming.largest(listOf(ring, ring))))
    }

    @Test fun thePolesDoNotBreakThePoints() {
        val pts = CircleFraming.points(listOf(PreviewRing(89.9, 0.0, listOf(50_000.0))))
        assertTrue(pts.all { it.first in -85.0..85.0 && it.second in -180.0..180.0 })
    }

    @Test fun theCompactFormIsHalfButNeverBelowTheFloorOrAboveTheRoom() {
        assertEquals(400f, FormSheetSizing.compactDp(800f))
        assertEquals(240f, FormSheetSizing.compactDp(300f))
        assertEquals(200f, FormSheetSizing.compactDp(200f))
        assertTrue(FormSheetSizing.worthCompacting(800f))
        assertFalse(FormSheetSizing.worthCompacting(250f)) // 240 of 250 leaves no map
    }

    private fun stop(vararg alarms: EditableAlarm) = EditableStop("s", "S", 19.0, 72.8, alarms.toList())

    @Test fun aReloadKeepsTheDistancesTheUserSetForAlarmsStillArmed() {
        val old = mapOf("s" to listOf(EditableAlarm("a", 2_000.0, 1_000.0), EditableAlarm("b", 500.0, 500.0), EditableAlarm("new", 700.0, null)))
        // The trip now holds a (still at 1 km) and c (new from elsewhere); b rang.
        val now = listOf(stop(EditableAlarm("a", 1_000.0, 1_000.0), EditableAlarm("c", 300.0, 300.0)))
        val drafts = EditCarry.drafts(now, old).getValue("s")
        assertEquals(listOf("a", "c", "new"), drafts.map { it.id })
        assertEquals(2_000.0, drafts[0].meters) // the user's edit survives
        assertEquals(1_000.0, drafts[0].originalM)
        assertEquals(300.0, drafts[1].meters)
        assertEquals(null, drafts[2].originalM) // still an added alarm
    }

    @Test fun aNewStopLoadsAsTheTripHoldsIt() {
        val s2 = EditableStop("t", "T", 1.0, 2.0, listOf(EditableAlarm("x", 400.0, 400.0)))
        assertEquals(s2.alarms, EditCarry.drafts(listOf(s2), emptyMap()).getValue("t"))
        assertEquals(listOf("x"), EditCarry.armedIds(listOf(s2)))
    }
}
