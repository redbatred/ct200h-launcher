package com.ct200h.launcher.ui.car

import org.junit.Assert.assertEquals
import org.junit.Test

class QualityTest {
    @Test fun aChipThatKeepsUpStaysAtFullQuality() = assertEquals(Quality.FULL, nextQuality(Quality.FULL, drawn = 236, asked = 240))
    @Test fun aChipThatDropsAQuarterOfItsFramesStepsDown() = assertEquals(Quality.LIGHT, nextQuality(Quality.FULL, drawn = 170, asked = 240))
    @Test fun stillStrugglingStepsDownAgain() = assertEquals(Quality.HALF, nextQuality(Quality.LIGHT, drawn = 150, asked = 240))
    @Test fun theLowestStepStays() = assertEquals(Quality.HALF, nextQuality(Quality.HALF, drawn = 10, asked = 240))
    @Test fun qualityNeverClimbsBackSoItCannotFlicker() = assertEquals(Quality.LIGHT, nextQuality(Quality.LIGHT, drawn = 240, asked = 240))
    @Test fun tooFewFramesToJudgeChangesNothing() = assertEquals(Quality.FULL, nextQuality(Quality.FULL, drawn = 2, asked = 20))
}
