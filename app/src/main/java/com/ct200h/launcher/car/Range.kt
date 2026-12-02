package com.ct200h.launcher.car

import kotlin.math.roundToInt

/** The CT200h's tank, in litres. */
private const val TANK_L = 45.0
/** What the car typically uses, for before any trip has been measured. */
private const val TYPICAL_L100 = 4.5
private val BELIEVABLE = 2.5..15.0

/**
 * What this car usually uses per 100 km: its earlier trips, longer ones counting for more. With no
 * history the trip under way is used, and before that the car's typical figure.
 */
internal fun usualL100(trips: List<PastTrip>, current: Double?): Double {
    val known = trips.filter { it.l100 != null && it.l100 in BELIEVABLE && it.km > 0.0 }
    val km = known.sumOf { it.km }
    return when {
        km > 0.0 -> known.sumOf { it.km * it.l100!! } / km
        current != null && current in BELIEVABLE -> current
        else -> TYPICAL_L100
    }
}

/** How far the fuel in the tank should take the car, to the nearest ten kilometres. */
internal fun rangeKm(fuelPct: Double?, l100: Double): Int? {
    if (fuelPct == null || l100 <= 0.0) return null
    val km = TANK_L * fuelPct.coerceIn(0.0, 100.0) / 100.0 / l100 * 100.0
    return (km / 10.0).roundToInt() * 10
}

internal fun rangeText(km: Int?): String? = km?.let { "About $it km left" }
