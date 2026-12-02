package com.ct200h.launcher.status

/** Road speeds at which the music is turned up one more step, to stay ahead of road and wind noise. */
private val STEP_UP_AT = doubleArrayOf(50.0, 90.0, 120.0)
/** A step is only taken back once the car is this far below where it was added, so it does not hunt. */
private const val SLACK_KMH = 10.0

/** How many volume steps to have added at this speed, given how many are added now. */
internal fun nextBoost(current: Int, kmh: Double?): Int {
    if (kmh == null) return current
    val reached = STEP_UP_AT.count { kmh >= it }
    if (reached > current) return reached
    var steps = current.coerceIn(0, STEP_UP_AT.size)
    while (steps > 0 && kmh < STEP_UP_AT[steps - 1] - SLACK_KMH) steps--
    return steps
}
