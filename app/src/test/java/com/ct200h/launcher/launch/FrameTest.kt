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

    // Android 14 draws its own window buttons along the top of a windowed app. The window is made
    // taller by that much, so the buttons sit above the frame the driver sees.
    @Test fun android14sButtonBarIs42DensityPixelsTall() = assertEquals(63, buttonBar(sdk = 34, density = 1.5f))
    @Test fun olderAndroidGetsNoExtraHeight() = assertEquals(0, buttonBar(sdk = 33, density = 1.5f))
    @Test fun theWindowIsRaisedByTheButtonBar() = assertEquals(Frame(176, 69, 1272, 1032), f.raised(63))
    @Test fun theWindowNeverLeavesTheTopOfTheScreen() = assertEquals(0, f.raised(500).top)
}

class DisplacedTest {
    private val want = Frame(176, 69, 1272, 1032)
    @org.junit.Test fun aWindowWhereItBelongsIsNotDisplaced() = org.junit.Assert.assertEquals(false, displaced(want, want))
    @org.junit.Test fun aPixelOrTwoOfRoundingIsNotDisplaced() = org.junit.Assert.assertEquals(false, displaced(want, Frame(177, 68, 1273, 1031)))
    @org.junit.Test fun aWindowMovedAsideIsDisplaced() = org.junit.Assert.assertEquals(true, displaced(want, Frame(301, 144, 1397, 1107)))
    @org.junit.Test fun aWindowResizedIsDisplaced() = org.junit.Assert.assertEquals(true, displaced(want, Frame(176, 69, 1100, 1032)))
}

class WindowedTest {
    @org.junit.Test fun anAppFillingTheScreenIsNotWindowed() = org.junit.Assert.assertEquals(false, windowed(Frame(0, 0, 2000, 1200), 2000, 1200))
    @org.junit.Test fun roomLeftForAndroidsBarsIsStillFullScreen() = org.junit.Assert.assertEquals(false, windowed(Frame(0, 48, 2000, 1140), 2000, 1200))
    @org.junit.Test fun oneOfTwoPanesSideBySideIsNotWindowed() {
        org.junit.Assert.assertEquals(false, windowed(Frame(0, 0, 820, 1200), 2000, 1200))
        org.junit.Assert.assertEquals(false, windowed(Frame(820, 0, 2000, 1200), 2000, 1200))
    }
    @org.junit.Test fun anAppInASmallWindowIsWindowed() = org.junit.Assert.assertEquals(true, windowed(Frame(301, 144, 1397, 1107), 2000, 1200))
}
