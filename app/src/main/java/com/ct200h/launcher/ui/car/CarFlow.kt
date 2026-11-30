package com.ct200h.launcher.ui.car

import com.ct200h.launcher.car.Drive
import kotlin.math.hypot

/** A point on the car picture, as a fraction of its width and height. */
data class P(val x: Float, val y: Float)

enum class Tint { ELECTRIC, RECOVERY, ENGINE }

/** Energy moving along [path], from its first point to its last. */
data class Flow(val path: List<P>, val tint: Tint)

/** The high voltage cable, from the battery plug forward to the front wheel arch. */
internal val CABLE = listOf(P(0.314f, 0.571f), P(0.333f, 0.608f), P(0.361f, 0.628f), P(0.506f, 0.684f))
/** From the motor out to the hub of the driven front wheel. */
internal val SHAFT = listOf(P(0.690f, 0.700f), P(0.583f, 0.753f))
/** From the engine down into the transaxle beneath it. */
internal val ENGINE_DROP = listOf(P(0.728f, 0.540f), P(0.724f, 0.665f))

internal fun flowsFor(drive: Drive): List<Flow> = when (drive) {
    Drive.ELECTRIC -> listOf(Flow(CABLE, Tint.ELECTRIC), Flow(SHAFT, Tint.ELECTRIC))
    Drive.REGEN -> listOf(Flow(SHAFT.reversed(), Tint.RECOVERY), Flow(CABLE.reversed(), Tint.RECOVERY))
    Drive.ENGINE -> listOf(Flow(ENGINE_DROP, Tint.ENGINE), Flow(SHAFT, Tint.ENGINE))
    Drive.CHARGING -> listOf(Flow(ENGINE_DROP, Tint.ENGINE), Flow(CABLE.reversed(), Tint.ELECTRIC))
    Drive.READY, Drive.UNKNOWN -> emptyList()
}

internal fun pathLength(path: List<P>): Float =
    path.zipWithNext { a, b -> hypot(b.x - a.x, b.y - a.y) }.sum()

/** The point a fraction [t] (0 to 1) of the way along [path], measured by distance. */
internal fun pointAlong(path: List<P>, t: Float): P {
    var left = pathLength(path) * t.coerceIn(0f, 1f)
    for ((a, b) in path.zipWithNext()) {
        val d = hypot(b.x - a.x, b.y - a.y)
        if (left <= d && d > 0f) return P(a.x + (b.x - a.x) * left / d, a.y + (b.y - a.y) * left / d)
        left -= d
    }
    return path.last()
}

private val previewOrder = listOf(Drive.ELECTRIC, Drive.ENGINE, Drive.REGEN, Drive.CHARGING, Drive.READY)

/** The next mode to show when the car is tapped with no plug connected. */
internal fun nextPreview(current: Drive?): Drive =
    previewOrder[(previewOrder.indexOf(current) + 1) % previewOrder.size]
