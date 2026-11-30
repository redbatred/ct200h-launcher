package com.ct200h.launcher.car

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NoticesTest {
    private val fine = CarReadings(rpm = 1500.0, speedKmh = 50.0, coolantC = 88.0, fuelPct = 48.0, batteryPct = 62.0)

    @Test fun nothingToSayWhenAllIsWell() = assertNull(notice(fine))
    @Test fun nothingToSayWithoutReadings() = assertNull(notice(CarReadings()))
    @Test fun lowFuelSpeaksUp() = assertEquals("Low fuel", notice(fine.copy(fuelPct = 9.0))!!.title)
    @Test fun lowFuelSaysHowMuchIsLeft() = assertEquals("About 9% left in the tank.", notice(fine.copy(fuelPct = 9.4))!!.detail)
    @Test fun aColdRunningEngineIsWarmingUp() = assertEquals("Engine warming up", notice(fine.copy(coolantC = 31.0))!!.title)
    @Test fun aColdEngineThatIsOffSaysNothing() = assertNull(notice(fine.copy(coolantC = 12.0, rpm = 0.0)))
    @Test fun aHotEngineWarns() = assertEquals("Engine running hot", notice(fine.copy(coolantC = 109.0))!!.title)
    @Test fun aLowHybridBatterySpeaksUp() = assertEquals("Hybrid battery low", notice(fine.copy(batteryPct = 18.0))!!.title)
    @Test fun theMostUrgentThingWins() {
        assertEquals("Engine running hot", notice(fine.copy(coolantC = 110.0, fuelPct = 5.0))!!.title)
        assertEquals("Low fuel", notice(fine.copy(fuelPct = 5.0, batteryPct = 10.0, coolantC = 20.0))!!.title)
    }
}
