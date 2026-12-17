package io.github.vedantjoshi23.kairos.feature.trip.domain

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Bug 14: an armed trip with no running service is offered for resume at launch, whatever else is on screen. */
class ResumeOfferTest {
    private val armed = TripBootRecord("t", armed = true, destinationLabel = "Home", alarmStates = listOf("ARMED"), heartbeat = null)

    @Test fun anArmedTripWithoutAServiceIsOffered() = assertTrue(ResumeOffer.shouldOffer(armed, serviceRunning = false, resumable = true))

    @Test fun aRunningServiceNeedsNoOffer() = assertFalse(ResumeOffer.shouldOffer(armed, serviceRunning = true, resumable = true))

    @Test fun nothingArmedNeedsNoOffer() {
        assertFalse(ResumeOffer.shouldOffer(null, serviceRunning = false, resumable = true))
        assertFalse(ResumeOffer.shouldOffer(armed.copy(armed = false), serviceRunning = false, resumable = true))
    }

    /** C3: an armed record whose stored trip has nothing live to restore is not offered. */
    @Test fun anArmedRecordWithNothingToRestoreIsNotOffered() = assertFalse(ResumeOffer.shouldOffer(armed, serviceRunning = false, resumable = false))

    @Test fun anArmedRecordWithATripToRestoreIsOffered() = assertTrue(ResumeOffer.shouldOffer(armed, serviceRunning = false, resumable = true))

    /** C4: the resume extra is honoured only on a fresh launch from the alert, never on a recreation or a relaunch from Recents. */
    @Test fun theResumeExtraIsHonouredOnlyOnAFreshLaunch() {
        for (hasExtra in listOf(false, true)) {
            for (restored in listOf(false, true)) {
                for (fromHistory in listOf(false, true)) {
                    val expected = hasExtra && !restored && !fromHistory
                    kotlin.test.assertEquals(expected, ResumeLaunch.honour(hasExtra, restored, fromHistory), "extra=$hasExtra restored=$restored history=$fromHistory")
                }
            }
        }
    }
}
