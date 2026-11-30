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
        assertEquals(setOf(Part.BATTERY, Part.CABLE, Part.INVERTER, Part.MOTOR, Part.SHAFT), lit(Drive.ELECTRIC))
    @Test fun engineLightsTheEnginePathNotTheBattery() =
        assertEquals(setOf(Part.TANK, Part.FUEL, Part.INTAKE, Part.ENGINE, Part.EXHAUST, Part.COOLANT, Part.RADIATOR, Part.MOTOR, Part.SHAFT), lit(Drive.ENGINE))
    @Test fun chargingLightsEngineAndBatteryButNotTheWheels() =
        assertEquals(setOf(Part.TANK, Part.FUEL, Part.INTAKE, Part.ENGINE, Part.EXHAUST, Part.COOLANT, Part.RADIATOR, Part.MOTOR, Part.INVERTER, Part.CABLE, Part.BATTERY), lit(Drive.CHARGING))
    @Test fun electricFlowsForwardAndRecoveryFlowsBack() {
        assertTrue(looksFor(Drive.ELECTRIC).getValue(Part.CABLE).flow > 0f)
        assertTrue(looksFor(Drive.ELECTRIC).getValue(Part.SHAFT).flow > 0f)
        assertTrue(looksFor(Drive.REGEN).getValue(Part.CABLE).flow < 0f)
        assertTrue(looksFor(Drive.REGEN).getValue(Part.SHAFT).flow < 0f)
        assertTrue(looksFor(Drive.CHARGING).getValue(Part.CABLE).flow < 0f)
    }
    @Test fun solidPartsDoNotFlow() =
        Drive.entries.forEach { d -> Part.entries.filter { it.bands == 0f }.forEach { assertEquals(0f, looksFor(d).getValue(it).flow, 0f) } }
    @Test fun recoveryLightsTheBrakesAndNothingElseDoes() {
        assertTrue(Part.BRAKES in lit(Drive.REGEN))
        Drive.entries.filter { it != Drive.REGEN }.forEach { assertTrue(Part.BRAKES !in lit(it)) }
    }
    @Test fun fuelRunsForwardOnlyWhenTheEngineRuns() {
        assertTrue(looksFor(Drive.ENGINE).getValue(Part.FUEL).flow > 0f)
        assertTrue(looksFor(Drive.CHARGING).getValue(Part.FUEL).flow > 0f)
        assertEquals(0f, looksFor(Drive.ELECTRIC).getValue(Part.FUEL).flow, 0f)
    }
    @Test fun cellsFollowTheChargeAndAreAllLitWhenItIsUnknown() {
        assertEquals(0.62f, cellsLit(62.0), 0.0001f); assertEquals(1f, cellsLit(null), 0f)
        assertEquals(0f, cellsLit(-5.0), 0f); assertEquals(1f, cellsLit(140.0), 0f)
    }
    @Test fun airAndCoolantMoveOnlyWhenTheEngineRuns() {
        assertTrue(looksFor(Drive.ENGINE).getValue(Part.INTAKE).flow > 0f); assertTrue(looksFor(Drive.ENGINE).getValue(Part.COOLANT).flow > 0f)
        assertEquals(0f, looksFor(Drive.ELECTRIC).getValue(Part.INTAKE).flow, 0f); assertEquals(0f, looksFor(Drive.REGEN).getValue(Part.COOLANT).flow, 0f)
    }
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
