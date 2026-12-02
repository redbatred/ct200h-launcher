package com.ct200h.launcher.status

import org.junit.Assert.assertEquals
import org.junit.Test

class SpeedVolumeTest {
    @Test fun townSpeedsAddNothing() { assertEquals(0, nextBoost(0, 30.0)); assertEquals(0, nextBoost(0, 49.0)) }
    @Test fun eachBandAddsOneStep() {
        assertEquals(1, nextBoost(0, 55.0)); assertEquals(2, nextBoost(0, 95.0)); assertEquals(3, nextBoost(0, 130.0))
    }
    @Test fun slowingJustBelowABandKeepsTheStep() = assertEquals(1, nextBoost(1, 45.0))
    @Test fun slowingWellBelowABandDropsTheStep() = assertEquals(0, nextBoost(1, 38.0))
    @Test fun aLongDropFallsMoreThanOneStep() = assertEquals(0, nextBoost(3, 20.0))
    @Test fun noSpeedReadingKeepsThingsAsTheyAre() = assertEquals(2, nextBoost(2, null))
}
