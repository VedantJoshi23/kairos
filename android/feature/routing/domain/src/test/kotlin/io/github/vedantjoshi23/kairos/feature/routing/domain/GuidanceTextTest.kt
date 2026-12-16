package io.github.vedantjoshi23.kairos.feature.routing.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class GuidanceTextTest {
    @Test fun anInstructionReadsInsideASentence() {
        assertEquals("turn left", GuidanceText.lowerFirst("Turn left"))
        assertEquals("keep right at the fork", GuidanceText.lowerFirst("keep right at the fork"))
        assertEquals("", GuidanceText.lowerFirst(""))
    }
}
