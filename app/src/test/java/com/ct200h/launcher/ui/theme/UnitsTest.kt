package com.ct200h.launcher.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class UnitsTest {
    @Test fun unitIsOneHundredthOfWidth() {
        assertEquals(20f, unitPx(2000), 0.001f)
        assertEquals(12.8f, unitPx(1280), 0.001f)
    }
}
