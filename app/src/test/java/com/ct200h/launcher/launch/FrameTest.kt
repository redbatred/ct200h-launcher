package com.ct200h.launcher.launch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameTest {
    private val f = navFrame(width = 2000, height = 1200)

    @Test fun theFrameLeavesTheRailFree() = assertEquals(176, f.left)
    @Test fun theFrameLeavesTheDateAndClockFree() = assertEquals(132, f.top)
    @Test fun theFrameCoversOnlyTheMapCardSoMusicAndPlacesStay() = assertEquals(1272, f.right)
    @Test fun theFrameStopsAboveTheBottomBar() = assertEquals(1032, f.bottom)
    @Test fun theFrameScalesWithTheScreen() {
        val small = navFrame(1000, 600)
        assertEquals(88, small.left); assertEquals(516, small.bottom)
    }
    @Test fun theFrameIsAlwaysARealArea() = assertTrue(navFrame(100, 60).let { it.right > it.left && it.bottom > it.top })
}
