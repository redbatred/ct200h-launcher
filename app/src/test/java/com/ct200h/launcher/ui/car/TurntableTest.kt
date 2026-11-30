package com.ct200h.launcher.ui.car

import org.junit.Assert.assertEquals
import org.junit.Test

class TurntableTest {
    @Test fun theArcRunsFromTheFirstPictureToTheLast() {
        assertEquals(0, frameFor(0f, 126)); assertEquals(125, frameFor(1f, 126)); assertEquals(63, frameFor(0.5f, 127))
    }
    @Test fun positionsPastEitherEndStayOnTheEndPictures() {
        assertEquals(0, frameFor(-0.4f, 126)); assertEquals(125, frameFor(1.7f, 126))
    }
    @Test fun noPicturesMeansTheFirstOne() = assertEquals(0, frameFor(0.5f, 0))
    @Test fun draggingLeftGoesRoundTheCar() =
        assertEquals(0.35f, sweepAfterDrag(0f, dragPx = -500f, widthPx = 1000f), 0.0001f)
    @Test fun draggingRightComesBack() =
        assertEquals(0.15f, sweepAfterDrag(0.5f, dragPx = 500f, widthPx = 1000f), 0.0001f)
    @Test fun dragStopsAtBothEnds() {
        assertEquals(0f, sweepAfterDrag(0.1f, dragPx = 900f, widthPx = 1000f), 0f)
        assertEquals(1f, sweepAfterDrag(0.9f, dragPx = -900f, widthPx = 1000f), 0f)
    }
}
