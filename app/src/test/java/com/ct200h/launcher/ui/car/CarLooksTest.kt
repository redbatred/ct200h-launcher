package com.ct200h.launcher.ui.car

import com.ct200h.launcher.car.Drive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CarLooksTest {
    private fun lit(drive: Drive) = looksFor(drive).filterValues { it.power > IDLE.power }.keys

    @Test fun nothingIsLitWhenReadyOrUnknown() {
        assertTrue(lit(Drive.READY).isEmpty()); assertTrue(lit(Drive.UNKNOWN).isEmpty())
    }
    @Test fun everyPartAlwaysHasALook() =
        Drive.entries.forEach { assertEquals(Part.entries.toSet(), looksFor(it).keys) }
    @Test fun electricLightsTheBatteryPathNotTheEngine() =
        assertEquals(setOf(Part.BATTERY, Part.CABLE, Part.MOTOR, Part.SHAFT), lit(Drive.ELECTRIC))
    @Test fun engineLightsTheEnginePathNotTheBattery() =
        assertEquals(setOf(Part.ENGINE, Part.MOTOR, Part.SHAFT), lit(Drive.ENGINE))
    @Test fun chargingLightsEngineAndBatteryButNotTheWheels() =
        assertEquals(setOf(Part.ENGINE, Part.MOTOR, Part.CABLE, Part.BATTERY), lit(Drive.CHARGING))
    @Test fun electricFlowsForwardAndRecoveryFlowsBack() {
        assertTrue(looksFor(Drive.ELECTRIC).getValue(Part.CABLE).flow > 0f)
        assertTrue(looksFor(Drive.ELECTRIC).getValue(Part.SHAFT).flow > 0f)
        assertTrue(looksFor(Drive.REGEN).getValue(Part.CABLE).flow < 0f)
        assertTrue(looksFor(Drive.REGEN).getValue(Part.SHAFT).flow < 0f)
        assertTrue(looksFor(Drive.CHARGING).getValue(Part.CABLE).flow < 0f)
    }
    @Test fun solidPartsDoNotFlow() =
        Drive.entries.forEach { d -> listOf(Part.BATTERY, Part.MOTOR, Part.ENGINE).forEach { assertEquals(0f, looksFor(d).getValue(it).flow, 0f) } }
    @Test fun recoveryUsesItsOwnColour() =
        assertEquals(RECOVERY_COLOUR, looksFor(Drive.REGEN).getValue(Part.BATTERY).colour)

    @Test fun easingMovesPartOfTheWayAndNeverOvershoots() {
        assertEquals(0.5f, ease(0f, 1f, rate = 1f, dt = 0.6931f), 0.01f)
        assertEquals(1f, ease(0f, 1f, rate = 1f, dt = 100f), 0.001f)
    }
    @Test fun theShortWayHomeGoesRoundTheNearSide() {
        assertEquals(-10f, shortestTurn(from = 45f, to = 35f), 0.001f)
        assertEquals(20f, shortestTurn(from = 350f, to = 10f), 0.001f)
        assertEquals(-20f, shortestTurn(from = 10f, to = 350f), 0.001f)
        assertEquals(40f, shortestTurn(from = -725f, to = 35f), 0.001f)
    }
}
