package com.ct200h.launcher.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TouchSoundTest {
    @Test fun withTheMusicLowTheClickIsQuietButThere() = assertEquals(0.15f, clickLevel(0f), 0.001f)
    @Test fun withTheMusicUpTheClickRisesToBeHeard() = assertTrue(clickLevel(0.8f) > clickLevel(0.3f))
    @Test fun theClickNeverGetsLoud() { assertEquals(0.5f, clickLevel(1f), 0.001f); assertEquals(0.5f, clickLevel(3f), 0.001f) }
}
