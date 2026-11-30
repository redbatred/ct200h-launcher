package com.ct200h.launcher.car

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CarLogicTest {
    // where the power is going
    @Test fun unknownWithoutData() {
        assertEquals(Drive.UNKNOWN, inferDrive(rpm = null, speedKmh = 30.0, previousSpeedKmh = 30.0))
        assertEquals(Drive.UNKNOWN, inferDrive(rpm = 900.0, speedKmh = null, previousSpeedKmh = null))
    }
    @Test fun stoppedWithEngineOffIsReady() = assertEquals(Drive.READY, inferDrive(0.0, 0.0, 0.0))
    @Test fun stoppedWithEngineOnIsCharging() = assertEquals(Drive.CHARGING, inferDrive(1100.0, 0.0, 0.0))
    @Test fun movingWithEngineOnIsEngine() = assertEquals(Drive.ENGINE, inferDrive(1800.0, 50.0, 50.0))
    @Test fun movingWithEngineOffIsElectric() = assertEquals(Drive.ELECTRIC, inferDrive(0.0, 30.0, 30.0))
    @Test fun slowingWithEngineOffIsRegen() = assertEquals(Drive.REGEN, inferDrive(0.0, 30.0, 33.0))
    @Test fun firstSampleWhileMovingIsElectricNotRegen() = assertEquals(Drive.ELECTRIC, inferDrive(0.0, 30.0, null))

    // fuel use
    @Test fun prefersTheCarsOwnFuelRate() = assertEquals(2.5, fuelLitresPerHour(2.5, maf = 10.0, rpm = 1500.0)!!, 0.001)
    @Test fun estimatesFromAirflow() = assertEquals(3.288, fuelLitresPerHour(null, maf = 10.0, rpm = 1500.0)!!, 0.01)
    @Test fun engineOffUsesNoFuel() = assertEquals(0.0, fuelLitresPerHour(null, maf = 2.0, rpm = 0.0)!!, 0.0)
    @Test fun unknownWhenNothingToGoOn() = assertNull(fuelLitresPerHour(null, null, 1500.0))

    // trip
    @Test fun tripAddsDistanceTimeAndFuel() {
        val t = Trip().advance(dtMs = 3_600_000 / 2, speedKmh = 60.0, litresPerHour = 4.0, maxGapMs = Long.MAX_VALUE)
        assertEquals(30.0, t.distanceKm, 0.001); assertEquals(2.0, t.fuelL!!, 0.001)
        assertEquals(1_800_000, t.durationMs); assertEquals(6.67, t.averageL100()!!, 0.01)
        assertEquals(60.0, t.averageSpeedKmh()!!, 0.01)
    }
    @Test fun longGapsAreNotCounted() {
        val t = Trip().advance(dtMs = 60_000, speedKmh = 100.0, litresPerHour = 5.0)
        assertEquals(0.0, t.distanceKm, 0.0); assertEquals(0, t.durationMs)
    }
    @Test fun negativeTimeIsIgnored() = assertEquals(Trip(), Trip().advance(-500, 50.0, 3.0))
    @Test fun unknownSpeedStillCountsTime() {
        val t = Trip().advance(1000, null, null)
        assertEquals(1000, t.durationMs); assertEquals(0.0, t.distanceKm, 0.0); assertNull(t.fuelL)
    }
    @Test fun averageNeedsSomeDistance() {
        assertNull(Trip(distanceKm = 0.1, durationMs = 60_000, fuelL = 0.05).averageL100())
        assertNull(Trip(distanceKm = 10.0, durationMs = 60_000, fuelL = null).averageL100())
        assertNull(Trip().averageSpeedKmh())
    }

    // display
    @Test fun formatsFigures() {
        assertEquals("62%", percentText(61.6)); assertEquals("--", percentText(null))
        assertEquals("12.4 km", distanceText(12.44)); assertEquals("0.0 km", distanceText(0.0))
        assertEquals("1 h 05 min", durationText(65 * 60_000L)); assertEquals("7 min", durationText(7 * 60_000L + 59_000))
        assertEquals("4.6 L/100 km", consumptionText(4.57)); assertEquals("--", consumptionText(null))
        assertEquals("88°", tempText(88.4)); assertEquals("--", tempText(null))
    }
    @Test fun percentIsClamped() { assertEquals("100%", percentText(104.0)); assertEquals("0%", percentText(-3.0)) }
}
