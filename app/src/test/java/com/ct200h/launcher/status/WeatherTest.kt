package com.ct200h.launcher.status

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WeatherTest {
    @Test fun url() = assertEquals(
        "https://api.open-meteo.com/v1/forecast?latitude=48.21&longitude=16.37&current=temperature_2m",
        weatherUrl(48.2082, 16.3738))
    @Test fun parsesCurrentTemperature() =
        assertEquals(9.3, parseTemperature("""{"current":{"temperature_2m":9.3}}""")!!, 0.001)
    @Test fun malformedOrMissingIsNull() {
        assertNull(parseTemperature("")); assertNull(parseTemperature("<html>"))
        assertNull(parseTemperature("""{"current":{}}"""))
        assertNull(parseTemperature("""{"current":{"temperature_2m":"warm"}}"""))
    }
}
