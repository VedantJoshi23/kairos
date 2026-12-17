package io.github.vedantjoshi23.kairos.feature.trip.domain

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Bug 14: an armed trip with no running service is offered for resume at launch, whatever else is on screen. */
class ResumeOfferTest {
    private val armed = TripBootRecord("t", armed = true, destinationLabel = "Home", alarmStates = listOf("ARMED"), heartbeat = null)

    @Test fun anArmedTripWithoutAServiceIsOffered() = assertTrue(ResumeOffer.shouldOffer(armed, serviceRunning = false))

    @Test fun aRunningServiceNeedsNoOffer() = assertFalse(ResumeOffer.shouldOffer(armed, serviceRunning = true))

    @Test fun nothingArmedNeedsNoOffer() {
        assertFalse(ResumeOffer.shouldOffer(null, serviceRunning = false))
        assertFalse(ResumeOffer.shouldOffer(armed.copy(armed = false), serviceRunning = false))
    }
}
