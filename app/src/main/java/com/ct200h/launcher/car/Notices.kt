package com.ct200h.launcher.car

import kotlin.math.roundToInt

/** Something the driver should know now. Shown only while it is true. */
data class Notice(val title: String, val detail: String)

/** At or below this the road may be icy, the same point at which cars show their snowflake. */
private const val ICE_BELOW_C = 3.0
/** With the car switched on its charger holds the 12 V battery well above this. */
private const val WEAK_VOLTS = 11.8

/**
 * The one thing most worth saying right now, or null when all is well. Most urgent first:
 * overheating, a weak 12 V battery, fuel, the hybrid battery, a cold engine, then ice on the road.
 * [outsideC] is the temperature outside, which is known even with no plug in the car.
 */
internal fun notice(r: CarReadings, outsideC: Double? = null): Notice? {
    val running = (r.rpm ?: 0.0) > 0.0
    val coolant = r.coolantC
    val fuel = r.fuelPct
    val battery = r.batteryPct
    val volts = r.volts
    return when {
        coolant != null && coolant >= 106.0 -> Notice("Engine running hot", "Stop when it is safe and let it cool.")
        volts != null && volts < WEAK_VOLTS -> Notice("12 V battery low", "Have it checked soon. A weak one can stop the car from starting.")
        fuel != null && fuel < 12.0 -> Notice("Low fuel", "About ${fuel.roundToInt()}% left in the tank.")
        battery != null && battery < 25.0 -> Notice("Hybrid battery low", "The engine will run more until it recovers.")
        coolant != null && coolant < 50.0 && running -> Notice("Engine warming up", "The engine runs more until it is warm.")
        outsideC != null && outsideC <= ICE_BELOW_C -> Notice("Ice possible", "It is ${outsideC.roundToInt()}° outside.")
        else -> null
    }
}
