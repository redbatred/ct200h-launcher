package com.ct200h.launcher.ui.setup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SetupStepsTest {
    @Test fun walksAllStepsInOrderThenEnds() {
        val seen = generateSequence(nextStep(null)) { nextStep(it) }.toList()
        assertEquals(SetupStep.values().toList(), seen)
        assertNull(nextStep(SetupStep.PLACES))
    }
}
