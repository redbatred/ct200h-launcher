package com.ct200h.launcher.ui.car

import com.ct200h.launcher.car.Drive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CarMotionTest {
    @Test fun wheelsStandStillWhenTheCarDoes() {
        assertEquals(0f, wheelTurnRate(0.0), 0f); assertEquals(0f, wheelTurnRate(null), 0f)
    }
    @Test fun wheelsTurnOnceForEveryRollOfTheTyre() =
        // 36 km/h is 10 m/s; a tyre 0.33 m in radius rolls 2.07 m a turn
        assertEquals(360f * 10f / (2f * Math.PI.toFloat() * 0.33f), wheelTurnRate(36.0), 0.5f)
    @Test fun previewGivesMovingModesASpeedAndStoppedOnesNone() {
        assertTrue(previewSpeed(Drive.ELECTRIC) > 0.0); assertTrue(previewSpeed(Drive.ENGINE) > previewSpeed(Drive.ELECTRIC))
        assertTrue(previewSpeed(Drive.REGEN) > 0.0)
        assertEquals(0.0, previewSpeed(Drive.CHARGING), 0.0); assertEquals(0.0, previewSpeed(Drive.READY), 0.0)
    }
    @Test fun electricLightsUpFromTheBatteryForward() {
        val order = listOf(Part.BATTERY, Part.CABLE, Part.INVERTER, Part.MOTOR, Part.SHAFT).map { lightDelay(Drive.ELECTRIC, it) }
        assertEquals(order.sorted(), order); assertEquals(0f, order.first(), 0f); assertTrue(order.last() > 0f)
    }
    @Test fun recoveryLightsUpFromTheWheelsBack() {
        val order = listOf(Part.BRAKES, Part.SHAFT, Part.MOTOR, Part.INVERTER, Part.CABLE, Part.BATTERY).map { lightDelay(Drive.REGEN, it) }
        assertEquals(order.sorted(), order); assertTrue(order.last() > order.first())
    }
    @Test fun engineLightsUpFromTheTankForward() {
        val order = listOf(Part.TANK, Part.FUEL, Part.ENGINE, Part.MOTOR, Part.SHAFT).map { lightDelay(Drive.ENGINE, it) }
        assertEquals(order.sorted(), order)
    }
    @Test fun noPartWaitsLongerThanASecond() =
        Drive.entries.forEach { d -> Part.entries.forEach { assertTrue(lightDelay(d, it) in 0f..1f) } }
    @Test fun lightRunsFasterOnTheOpenRoadButWithinLimits() {
        assertEquals(0.65f, flowPace(null), 0f); assertEquals(0.65f, flowPace(0.0), 0f)
        assertTrue(flowPace(90.0) > flowPace(30.0)); assertEquals(1.6f, flowPace(400.0), 0f)
    }
    @Test fun settleStartsAtRestAndEndsAtRest() {
        assertEquals(0f, settle(0f), 0f); assertEquals(1f, settle(1f), 0f); assertEquals(1f, settle(9f), 0f)
        assertTrue(settle(0.5f) > 0.5f)
    }
}
