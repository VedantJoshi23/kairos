package io.github.vedantjoshi23.kairos.feature.trip.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class TripCardTextTest {
    @Test fun nextAlarmAheadAndInside() {
        assertEquals("Next alarm at 2 km · rings in about 3.0 km", TripCardText.nextAlarm(5_000.0, listOf(2_000.0, 500.0)))
        assertEquals("Next alarm at 2 km", TripCardText.nextAlarm(1_500.0, listOf(2_000.0)))
        assertEquals("Next alarm at 2 km", TripCardText.nextAlarm(null, listOf(2_000.0)))
        assertEquals("All alarms have rung", TripCardText.nextAlarm(100.0, emptyList()))
    }

    /** QA: after a snooze the card said "All alarms have rung". */
    @Test fun aSnoozedAlarmIsShownNotRung() {
        assertEquals("Snoozed · rings again soon", TripCardText.nextAlarm(100.0, emptyList(), snoozed = 1))
        assertEquals("2 alarms snoozed · they ring again soon", TripCardText.nextAlarm(100.0, emptyList(), snoozed = 2))
        assertEquals("Next alarm at 500 m · 1 snoozed", TripCardText.nextAlarm(400.0, listOf(500.0), snoozed = 1))
    }

    /** QA: after "Arm anyway" the card said "Next alarm at 1 km" while inside 1 km. */
    @Test fun anArmAnywayAlarmRingsNearTheStop() {
        assertEquals("Rings near the stop (about 100 m)", TripCardText.nextAlarm(300.0, listOf(1_000.0), ringsNearM = 100.0))
        assertEquals("Rings near the stop (about 100 m)", TripCardText.nextAlarm(null, listOf(1_000.0), ringsNearM = 100.0))
        // Outside it again (reverted to a radius alarm it would not be set, but outside reads as before).
        assertEquals("Next alarm at 1 km · rings in about 500 m", TripCardText.nextAlarm(1_500.0, listOf(1_000.0), ringsNearM = 100.0))
        assertEquals("All alarms have rung", TripCardText.nextAlarm(300.0, emptyList(), ringsNearM = 100.0))
    }
}
