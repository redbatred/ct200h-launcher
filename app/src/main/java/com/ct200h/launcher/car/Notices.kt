package com.ct200h.launcher.car

import kotlin.math.roundToInt

/** Something the driver should know now. Shown only while it is true. */
data class Notice(val title: String, val detail: String)

/**
 * The one thing most worth saying about the car right now, or null when all is well.
 * Most urgent first: overheating, then fuel, then the hybrid battery, then a cold engine.
 */
internal fun notice(r: CarReadings): Notice? {
    val running = (r.rpm ?: 0.0) > 0.0
    val coolant = r.coolantC
    val fuel = r.fuelPct
    val battery = r.batteryPct
    return when {
        coolant != null && coolant >= 106.0 -> Notice("Engine running hot", "Stop when it is safe and let it cool.")
        fuel != null && fuel < 12.0 -> Notice("Low fuel", "About ${fuel.roundToInt()}% left in the tank.")
        battery != null && battery < 25.0 -> Notice("Hybrid battery low", "The engine will run more until it recovers.")
        coolant != null && coolant < 50.0 && running -> Notice("Engine warming up", "The engine runs more until it is warm.")
        else -> null
    }
}
