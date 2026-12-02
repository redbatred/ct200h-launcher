package com.ct200h.launcher.status

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WeatherTest {
    @Test fun url() = assertEquals(
        "https://api.open-meteo.com/v1/forecast?latitude=48.21&longitude=16.37&current=temperature_2m,weather_code",
        weatherUrl(48.2082, 16.3738))
    @Test fun parsesCurrentTemperature() =
        assertEquals(9.3, parseTemperature("""{"current":{"temperature_2m":9.3}}""")!!, 0.001)
    @Test fun malformedOrMissingIsNull() {
        assertNull(parseTemperature("")); assertNull(parseTemperature("<html>"))
        assertNull(parseTemperature("""{"current":{}}"""))
        assertNull(parseTemperature("""{"current":{"temperature_2m":"warm"}}"""))
    }
    @Test fun readsWhatIsFalling() {
        assertEquals("Snow", parseSky("""{"current":{"temperature_2m":-2.0,"weather_code":73}}"""))
        assertEquals("Rain", parseSky("""{"current":{"weather_code":61}}"""))
        assertEquals("Rain", parseSky("""{"current":{"weather_code":81}}"""))
        assertEquals("Freezing rain", parseSky("""{"current":{"weather_code":66}}"""))
        assertEquals("Fog", parseSky("""{"current":{"weather_code":45}}"""))
        assertEquals("Storm", parseSky("""{"current":{"weather_code":95}}"""))
    }
    @Test fun clearAndCloudySkiesSayNothing() {
        assertNull(parseSky("""{"current":{"weather_code":0}}""")); assertNull(parseSky("""{"current":{"weather_code":3}}"""))
        assertNull(parseSky("""{"current":{}}""")); assertNull(parseSky("nonsense"))
    }
    @Test fun theSkyComesBeforeTheTemperature() {
        assertEquals("Snow, -5° outside", formatTemp(-5.0, "Snow"))
        assertEquals("9° outside", formatTemp(9.0, null))
        assertNull(formatTemp(null, "Rain"))
    }
}

class FreshTempTest {
    private val min = 60_000L
    @org.junit.Test fun recentReadingIsShown() =
        org.junit.Assert.assertEquals(9.0, freshTemp(9.0, fetchedAtMs = 0, nowMs = 29 * min)!!, 0.0)
    @org.junit.Test fun readingOlderThanThirtyMinutesIsHidden() =
        org.junit.Assert.assertNull(freshTemp(9.0, fetchedAtMs = 0, nowMs = 31 * min))
    @org.junit.Test fun readingFromTheFutureIsHidden() =
        org.junit.Assert.assertNull(freshTemp(9.0, fetchedAtMs = 10 * min, nowMs = 0))
    @org.junit.Test fun noReadingStaysHidden() =
        org.junit.Assert.assertNull(freshTemp(null, fetchedAtMs = 0, nowMs = 0))
}
