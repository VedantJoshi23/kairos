package io.github.vedantjoshi23.kairos.settings

import io.github.vedantjoshi23.kairos.feature.trip.domain.PreflightInput
import io.github.vedantjoshi23.kairos.feature.trip.domain.PreflightItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** UX-20: the readiness rows read the same Preflight evaluation as the arm form, for a 1 km alarm. */
class AlarmReadinessTest {
    private val ready = PreflightInput(
        disclosureRecorded = true,
        locationPermissionGranted = true,
        systemLocationOn = true,
        fixSourceAvailable = true,
        preciseGranted = true,
        reportedAccuracyM = null,
        notificationsGranted = true,
        alarmVolumeAboveZero = true,
        fullScreenIntentAvailable = true,
        smallestRadiusM = 1_000.0,
    )

    @Test fun everythingOnIsFourOkRowsInTheBriefsOrder() {
        val rows = AlarmReadiness.rows(ready)
        assertEquals(listOf("Notifications", "Full-screen alarms", "Alarm volume", "Precise location"), rows.map { it.title })
        assertTrue(rows.all { it.ok && it.status == "On" })
    }

    @Test fun eachInputFailsItsOwnRowAndNoOther() {
        assertEquals(listOf(false, true, true, true), AlarmReadiness.rows(ready.copy(notificationsGranted = false)).map { it.ok })
        assertEquals(listOf(true, false, true, true), AlarmReadiness.rows(ready.copy(fullScreenIntentAvailable = false)).map { it.ok })
        assertEquals(listOf(true, true, false, true), AlarmReadiness.rows(ready.copy(alarmVolumeAboveZero = false)).map { it.ok })
        assertEquals(listOf(true, true, true, false), AlarmReadiness.rows(ready.copy(preciseGranted = false)).map { it.ok })
    }

    @Test fun approximateOnlyIsAWarningForOneKilometre() {
        // 1 km is under the 3 km assumed approximate accuracy, so the arm form would block it too.
        val row = AlarmReadiness.rows(ready.copy(preciseGranted = false)).last()
        assertEquals(PreflightItem.PRECISION, row.item)
        assertFalse(row.ok)
    }

    @Test fun noLocationPermissionIsNotPreciseEitherAndFixesThePermission() {
        val row = AlarmReadiness.rows(ready.copy(locationPermissionGranted = false, preciseGranted = false)).last()
        assertEquals(PreflightItem.LOCATION_PERMISSION, row.item)
        assertFalse(row.ok)
    }

    @Test fun theFixIsNamedForItsRow() {
        assertEquals("Fix notifications", AlarmReadiness.fixDescription(AlarmReadiness.rows(ready).first()))
    }
}
