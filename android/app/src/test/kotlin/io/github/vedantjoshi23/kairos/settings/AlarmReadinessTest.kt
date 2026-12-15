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
        alarmVolume = 16, alarmVolumeMax = 16,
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
        assertEquals(listOf(true, true, false, true), AlarmReadiness.rows(ready.copy(alarmVolume = 0)).map { it.ok })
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

    @Test fun lowVolumeNamesTheLevelAndMutedSaysMuted() {
        fun status(level: Int) = AlarmReadiness.rows(ready.copy(alarmVolume = level))[2]
        assertEquals("Muted. Vibration and the screen will still wake you.", status(0).status)
        val low = status(1)
        assertFalse(low.ok)
        assertTrue(low.status.startsWith("Alarm volume is low (1 of 16)."), low.status)
        assertFalse(status(3).ok)
        assertTrue(status(4).ok)
    }

    @Test fun consentNotInForceIsALocationWarningWhoseFixIsTheDisclosure() {
        // DIV-027: the Android permission is on, but the user declined or withdrew the disclosure.
        val row = AlarmReadiness.rows(ready.copy(disclosureRecorded = false)).last()
        assertFalse(row.ok)
        assertEquals("Not agreed. Alarms need location.", row.status)
        assertEquals(PreflightItem.DISCLOSURE, row.item)
        // The other three rows are unaffected.
        assertEquals(listOf(true, true, true, false), AlarmReadiness.rows(ready.copy(disclosureRecorded = false)).map { it.ok })
        // Without the permission too, the consent still comes first.
        assertEquals(PreflightItem.DISCLOSURE, AlarmReadiness.rows(ready.copy(disclosureRecorded = false, locationPermissionGranted = false)).last().item)
        assertEquals(PreflightItem.LOCATION_PERMISSION, AlarmReadiness.rows(ready.copy(locationPermissionGranted = false)).last().item)
    }
}
