package com.ct200h.launcher.ui.car

import com.ct200h.launcher.car.Drive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CarFlowTest {
    private val line = listOf(P(0f, 0f), P(10f, 0f), P(10f, 10f))

    @Test fun pointAlongStartsAndEndsOnThePath() {
        assertEquals(P(0f, 0f), pointAlong(line, 0f))
        assertEquals(P(10f, 10f), pointAlong(line, 1f))
    }
    @Test fun pointAlongMeasuresByDistanceNotBySegment() {
        assertEquals(P(5f, 0f), pointAlong(line, 0.25f))
        assertEquals(P(10f, 5f), pointAlong(line, 0.75f))
    }
    @Test fun nothingFlowsWhenReadyOrUnknown() {
        assertTrue(flowsFor(Drive.READY).isEmpty()); assertTrue(flowsFor(Drive.UNKNOWN).isEmpty())
    }
    @Test fun electricRunsFromBatteryToTheWheel() {
        val flows = flowsFor(Drive.ELECTRIC)
        assertEquals(listOf(CABLE, SHAFT), flows.map { it.path })
        assertTrue(flows.all { it.tint == Tint.ELECTRIC })
    }
    @Test fun recoveryRunsTheOtherWay() {
        val flows = flowsFor(Drive.REGEN)
        assertEquals(listOf(SHAFT.reversed(), CABLE.reversed()), flows.map { it.path })
        assertTrue(flows.all { it.tint == Tint.RECOVERY })
    }
    @Test fun engineDrivesTheWheel() =
        assertEquals(listOf(ENGINE_DROP, SHAFT), flowsFor(Drive.ENGINE).map { it.path })
    @Test fun chargingSendsEnginePowerBackToTheBattery() {
        val flows = flowsFor(Drive.CHARGING)
        assertEquals(listOf(ENGINE_DROP, CABLE.reversed()), flows.map { it.path })
        assertEquals(listOf(Tint.ENGINE, Tint.ELECTRIC), flows.map { it.tint })
    }
    @Test fun previewStepsThroughEveryModeAndWraps() {
        assertEquals(Drive.ELECTRIC, nextPreview(null))
        assertEquals(Drive.ENGINE, nextPreview(Drive.ELECTRIC))
        assertEquals(Drive.REGEN, nextPreview(Drive.ENGINE))
        assertEquals(Drive.CHARGING, nextPreview(Drive.REGEN))
        assertEquals(Drive.READY, nextPreview(Drive.CHARGING))
        assertEquals(Drive.ELECTRIC, nextPreview(Drive.READY))
    }
}
