package com.ct200h.launcher.car

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ElectricTest {
    private val hour = 3_600_000L
    private fun drive(trip: Trip, km: Double, engineOn: Boolean?) =
        trip.advance(dtMs = hour, speedKmh = km, litresPerHour = null, maxGapMs = Long.MAX_VALUE, engineOn = engineOn)

    @Test fun distanceWithTheEngineOffCountsAsElectric() {
        val trip = drive(drive(Trip(), 6.0, engineOn = false), 4.0, engineOn = true)
        assertEquals(60, trip.electricShare())
    }
    @Test fun distanceTheCarSaidNothingAboutIsLeftOut() {
        val trip = drive(drive(Trip(), 5.0, engineOn = false), 20.0, engineOn = null)
        assertEquals(25.0, trip.distanceKm, 0.001)
        assertEquals(100, trip.electricShare())
    }
    @Test fun noShareUntilTheCarHasReportedHalfAKilometre() {
        assertNull(Trip().electricShare())
        assertNull(drive(Trip(), 0.3, engineOn = false).electricShare())
        assertNull(drive(Trip(), 30.0, engineOn = null).electricShare())
    }
    @Test fun shareIsShownAsAPercentage() { assertEquals("60%", shareText(60)); assertEquals("--", shareText(null)) }

    @Test fun aParkedCarWithNoTripIsNotTimed() = assertEquals(false, underWay(Trip(), speedKmh = 0.0, carOn = false))
    @Test fun aParkedCarWithNoSpeedReadingIsNotTimed() = assertEquals(false, underWay(Trip(), speedKmh = null, carOn = false))
    @Test fun movingStartsTheClock() = assertEquals(true, underWay(Trip(), speedKmh = 12.0, carOn = false))
    @Test fun aCarThatIsSwitchedOnIsTimedEvenStandingStill() = assertEquals(true, underWay(Trip(), speedKmh = 0.0, carOn = true))
    @Test fun waitingAtALightMidTripStillCounts() = assertEquals(true, underWay(Trip(distanceKm = 3.0), speedKmh = 0.0, carOn = false))
}
