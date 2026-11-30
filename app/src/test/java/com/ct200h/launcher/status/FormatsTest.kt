package com.ct200h.launcher.status

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FormatsTest {
    @Test fun date() = assertEquals("Monday 30 November", formatDate(LocalDate.of(2026, 11, 30)))
    @Test fun time() {
        assertEquals("10:42", formatTime(LocalTime.of(10, 42)))
        assertEquals("07:05", formatTime(LocalTime.of(7, 5)))
    }
    @Test fun tempRounds() {
        assertEquals("9° outside", formatTemp(9.4))
        assertEquals("-3° outside", formatTemp(-2.6))
    }
    @Test fun tempNeverPrintsMinusZero() = assertEquals("0° outside", formatTemp(-0.2))
    @Test fun unknownTempIsHidden() = assertNull(formatTemp(null))
}
