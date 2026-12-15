package io.github.vedantjoshi23.kairos.feature.location.platform

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import io.github.vedantjoshi23.kairos.feature.location.api.LocationAccess
import io.github.vedantjoshi23.kairos.feature.trip.domain.Preflight
import io.github.vedantjoshi23.kairos.feature.trip.domain.PreflightFinding
import io.github.vedantjoshi23.kairos.feature.trip.domain.PreflightInput
import io.github.vedantjoshi23.kairos.feature.trip.domain.PreflightItem
import io.github.vedantjoshi23.kairos.feature.trip.domain.Severity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * STD-TESTING rule 2(h): with Play services missing or outdated, pre-flight blocks the start
 * (slice 1 has no LocationManager adapter, so blocking is the required branch); a trip is
 * never started without a fix source (R26).
 *
 * Runs the real [AndroidLocationAccess] on the device; only the Play services status code is
 * simulated, because CI cannot uninstall or downgrade Play services on the emulator image.
 * Not automated: the Play-services-free device run (docs/spikes/DEVICE-CHECKLIST.md).
 */
@RunWith(AndroidJUnit4::class)
class PlayServicesPreflightTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    /** The same mapping MainActivity.preflightInput uses, with every other item passing. */
    private fun preflightFor(a: LocationAccess) = Preflight.check(
        PreflightInput(
            disclosureRecorded = true,
            locationPermissionGranted = true,
            systemLocationOn = true,
            fixSourceAvailable = a.fixSourceAvailable,
            preciseGranted = true,
            reportedAccuracyM = null,
            notificationsGranted = true,
            alarmVolume = 16, alarmVolumeMax = 16,
            fullScreenIntentAvailable = true,
            smallestRadiusM = 2_000.0,
        ),
    )

    @Test
    fun missingOrOutdatedPlayServicesBlocksTheStart() {
        val unavailable = mapOf(
            "missing" to ConnectionResult.SERVICE_MISSING,
            "outdated" to ConnectionResult.SERVICE_VERSION_UPDATE_REQUIRED,
            "updating" to ConnectionResult.SERVICE_UPDATING,
            "disabled" to ConnectionResult.SERVICE_DISABLED,
            "invalid" to ConnectionResult.SERVICE_INVALID,
        )
        for ((name, code) in unavailable) {
            val access = AndroidLocationAccess(context).apply { playServicesStatus = { code } }
            val a = access.current()
            assertFalse("Play services $name must not count as a fix source", a.fixSourceAvailable)
            val findings = preflightFor(a)
            assertEquals("Play services $name", listOf(PreflightFinding(PreflightItem.FIX_SOURCE, Severity.BLOCK)), findings)
            assertFalse("Play services $name must block Start trip", Preflight.canStart(findings))
        }
    }

    @Test
    fun availablePlayServicesLetsTheStartThrough() {
        val access = AndroidLocationAccess(context).apply { playServicesStatus = { ConnectionResult.SUCCESS } }
        val findings = preflightFor(access.current())
        assertTrue(findings.isEmpty())
        assertTrue(Preflight.canStart(findings))
    }

    @Test
    fun theRealCheckOnThisDeviceAgreesWithPlayServices() {
        val real = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context)
        val a = AndroidLocationAccess(context).current()
        assertEquals(real == ConnectionResult.SUCCESS, a.fixSourceAvailable)
        assertEquals(a.fixSourceAvailable, Preflight.canStart(preflightFor(a)))
    }
}
