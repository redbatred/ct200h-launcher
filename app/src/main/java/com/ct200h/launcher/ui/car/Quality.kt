package com.ct200h.launcher.ui.car

/**
 * How finely the 3D car is drawn. A unit whose graphics chip cannot keep up is stepped down so the
 * car stays smooth: first softer edges at a lower resolution, then every other frame.
 */
enum class Quality { FULL, LIGHT, HALF }

/** Fewer frames than this is too short a stretch to judge by. */
private const val ENOUGH_FRAMES = 60

/**
 * The quality to use next, given how many of the [asked] frames the chip actually took in the last
 * few seconds. It only ever steps down: climbing back up would make the picture change back and forth.
 */
internal fun nextQuality(now: Quality, drawn: Int, asked: Int): Quality =
    if (asked < ENOUGH_FRAMES || now == Quality.HALF || drawn >= asked * 0.75f) now else Quality.entries[now.ordinal + 1]

/**
 * Whether the car is doing nothing but its slow drift: its mode has settled, the wheels are still, no
 * energy is running, nobody is turning it and it has finished arriving. Then every other frame is
 * enough, which halves the work asked of the graphics chip while the screen simply sits there.
 */
internal fun atRest(settledFor: Float, wheelRate: Float, flowing: Boolean, turning: Boolean, arriving: Boolean): Boolean =
    settledFor > 3f && kotlin.math.abs(wheelRate) < 1f && !flowing && !turning && !arriving
