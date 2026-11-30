package com.ct200h.launcher.status

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZonedDateTime

class DaylightTest {
    private fun at(text: String) = ZonedDateTime.parse(text).toInstant().toEpochMilli()
    private val lat = 48.21; private val lon = 16.37   // Vienna

    @Test fun summerNoonSunIsHigh() = assertEquals(65.0, sunElevationDeg(at("2026-06-21T11:00:00Z"), lat, lon), 3.0)
    @Test fun winterNoonSunIsLow() = assertEquals(18.3, sunElevationDeg(at("2026-12-21T11:00:00Z"), lat, lon), 3.0)
    @Test fun middayIsNotNight() = assertFalse(isNight(at("2026-06-21T11:00:00Z"), lat, lon))
    @Test fun lateEveningIsNight() = assertTrue(isNight(at("2026-12-21T21:00:00Z"), lat, lon))
    @Test fun winterAfternoonDuskIsNight() = assertTrue(isNight(at("2026-12-21T16:30:00Z"), lat, lon))
    @Test fun summerEveningIsStillDay() = assertFalse(isNight(at("2026-06-21T17:30:00Z"), lat, lon))
    @Test fun nightDimsAndDayLeavesTheScreenAlone() {
        assertEquals(0.35f, brightnessFor(night = true), 0f); assertEquals(-1f, brightnessFor(night = false), 0f)
    }
}
