package com.ct200h.launcher.ui.car

import org.junit.Assert.assertEquals
import org.junit.Test

class RestTest {
    private fun rest(settledFor: Float = 10f, wheelRate: Float = 0f, flowing: Boolean = false, turning: Boolean = false, arriving: Boolean = false) =
        atRest(settledFor, wheelRate, flowing, turning, arriving)

    @Test fun aParkedCarLeftAloneIsAtRest() = assertEquals(true, rest())
    @Test fun aModeThatJustChangedIsStillSettling() = assertEquals(false, rest(settledFor = 1f))
    @Test fun turningWheelsAreNotAtRest() = assertEquals(false, rest(wheelRate = 40f))
    @Test fun energyFlowingIsNotAtRest() = assertEquals(false, rest(flowing = true))
    @Test fun aFingerTurningTheCarIsNotAtRest() = assertEquals(false, rest(turning = true))
    @Test fun theArrivalSweepIsNotAtRest() = assertEquals(false, rest(arriving = true))
}
