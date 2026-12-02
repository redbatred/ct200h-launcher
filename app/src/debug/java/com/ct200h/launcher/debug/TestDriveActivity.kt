package com.ct200h.launcher.debug

import android.app.Activity
import android.os.Bundle
import android.os.SystemClock
import com.ct200h.launcher.car.CarReadings
import com.ct200h.launcher.car.CarRepository

/**
 * Debug builds only. Makes the Car screen show a repeating made up drive, eight seconds
 * per phase: stopped, electric, engine, slowing down, stopped with the engine running.
 * Start with extra "phase" (0 to 4) to hold one phase.
 */
class TestDriveActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val fixed = intent.getIntExtra("phase", -1)
        val intent = intent
        val start = SystemClock.elapsedRealtime()
        CarRepository.demoReadings = {
            val t = (SystemClock.elapsedRealtime() - start) / 1000.0
            val phase = if (fixed >= 0) fixed else ((t / 8).toInt() % 5)
            val base = CarReadings(coolantC = 88.0, fuelPct = intent.getIntExtra("fuel", 48).toDouble(), batteryPct = 62.0, volts = 14.1)
            when (phase) {
                0 -> base.copy(rpm = 0.0, speedKmh = 0.0, litresPerHour = 0.0)
                1 -> base.copy(rpm = 0.0, speedKmh = 32.0, litresPerHour = 0.0)
                2 -> base.copy(rpm = 1850.0, speedKmh = 64.0, litresPerHour = 3.4)
                3 -> base.copy(rpm = 0.0, speedKmh = 60.0 - (t % 8) * 6, litresPerHour = 0.0)
                else -> base.copy(rpm = 1100.0, speedKmh = 0.0, litresPerHour = 0.7)
            }
        }
        finish()
    }
}
