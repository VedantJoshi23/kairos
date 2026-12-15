package io.github.vedantjoshi23.kairos.feature.routing.domain

import io.github.vedantjoshi23.kairos.feature.routing.domain.TestRoutes.p
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GuidanceEngineTest {
    private val engine = GuidanceEngine(TestRoutes.route)

    @Test fun theRouteIsOneLineFromItsFirstPointToItsLast() {
        assertEquals(TestRoutes.p(0.0, 0.0), engine.path.first())
        assertEquals(TestRoutes.p(400.0, 450.0), engine.path.last())
        assertEquals(2, engine.legCount)
    }

    @Test fun atTheStartItIsOnTheFirstStepWithFourHundredMetresToGo() {
        val f = engine.update(p(0.0, 0.0), 5.0)
        assertEquals(0, f.stepIndex)
        assertEquals(400.0, f.remainingStepM, 2.0)
        assertEquals(550.0, f.remainingLegM, 2.0)
        assertFalse(f.arrived)
        assertFalse(f.offRoute)
        assertEquals(90.0, f.headingDeg, 1.0)
    }

    @Test fun alongTheFirstStepTheDistanceFalls() {
        val f = engine.update(p(300.0, 0.0), 5.0)
        assertEquals(0, f.stepIndex)
        assertEquals(100.0, f.remainingStepM, 2.0)
    }

    @Test fun afterTheTurnItIsOnTheSecondStepHeadingNorth() {
        val f = engine.update(p(400.0, 60.0), 5.0)
        assertEquals(1, f.stepIndex)
        assertEquals(90.0, f.remainingStepM, 2.0)
        assertEquals(0.0, f.headingDeg, 1.0)
    }

    @Test fun withinThirtyMetresOfTheStopTheLegIsArrived() {
        assertTrue(engine.update(p(400.0, 130.0), 5.0).arrived)
        assertFalse(engine.update(p(400.0, 100.0), 5.0).arrived)
    }

    @Test fun twoHundredMetresFromTheLineIsOffRouteUnlessTheFixIsPoor() {
        assertTrue(GuidanceEngine(TestRoutes.route).update(p(200.0, 200.0), 5.0).offRoute)
        assertFalse(GuidanceEngine(TestRoutes.route).update(p(200.0, 200.0), 250.0).offRoute)
    }

    @Test fun aFixWithinItsOwnAccuracyOfTheLineIsOnRoute() {
        assertFalse(engine.update(p(200.0, 80.0), 90.0).offRoute)
    }

    @Test fun movingWellPastTheStopMovesOnToTheNextLeg() {
        engine.update(p(400.0, 140.0), 5.0)
        val f = engine.update(p(400.0, 300.0), 5.0)
        assertEquals(1, f.leg)
        assertEquals(3, f.stepIndex)
        assertEquals(150.0, f.remainingLegM, 2.0)
    }

    @Test fun alignLegNeverGoesBackwardsOrPastTheLastLeg() {
        engine.alignLeg(1)
        assertEquals(1, engine.leg)
        engine.alignLeg(0)
        assertEquals(1, engine.leg)
        engine.alignLeg(9)
        assertEquals(1, engine.leg)
        assertFalse(engine.advanceLeg())
    }

    @Test fun advanceLegMovesToTheNextLegOnce() {
        assertTrue(engine.advanceLeg())
        assertEquals(1, engine.leg)
        val initial = engine.initial()
        assertEquals(3, initial.stepIndex)
        assertEquals(300.0, initial.remainingStepM, 2.0)
    }

    @Test fun anEmptyStepListHasNoProgress() {
        val e = GuidanceEngine(GuidanceRoute(emptyList(), "", null, null))
        assertEquals(0, e.legCount)
        assertEquals(0, e.initial().stepIndex)
        assertTrue(e.update(p(0.0, 0.0), 5.0).offRoute)
    }
}
