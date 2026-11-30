package com.ct200h.launcher.ui.car

import com.ct200h.launcher.car.Drive
import kotlin.math.exp

/** The parts drawn inside the 3D car. The names match the objects in the model file. */
enum class Part(val node: String) {
    BATTERY("battery"), CABLE("cable"), MOTOR("motor"), ENGINE("engine"), SHAFT("shaft")
}

/** A colour as linear red, green, blue. */
data class Rgb(val r: Float, val g: Float, val b: Float)

/**
 * How one part is drawn: its [colour], how brightly it glows ([power]), and whether light
 * runs along it. [flow] is the speed of that light in bands per second: positive runs from
 * the battery end towards the wheels, negative runs back, zero is a steady glow.
 */
data class Look(val colour: Rgb, val power: Float, val flow: Float = 0f)

internal val ELECTRIC_COLOUR = Rgb(0.08f, 0.30f, 1.00f)
internal val RECOVERY_COLOUR = Rgb(0.08f, 0.85f, 0.50f)
internal val ENGINE_COLOUR = Rgb(0.42f, 0.41f, 0.40f)
internal val IDLE = Look(Rgb(0.55f, 0.60f, 0.70f), 0.22f)

private const val BRIGHT = 0.95f
private const val SPEED = 0.9f

internal fun looksFor(drive: Drive): Map<Part, Look> {
    val looks = Part.entries.associateWith { IDLE }.toMutableMap()
    fun light(colour: Rgb, vararg parts: Part) = parts.forEach { looks[it] = Look(colour, BRIGHT) }
    fun run(colour: Rgb, part: Part, direction: Float) { looks[part] = Look(colour, BRIGHT, SPEED * direction) }
    when (drive) {
        Drive.ELECTRIC -> {
            light(ELECTRIC_COLOUR, Part.BATTERY, Part.MOTOR)
            run(ELECTRIC_COLOUR, Part.CABLE, 1f); run(ELECTRIC_COLOUR, Part.SHAFT, 1f)
        }
        Drive.REGEN -> {
            light(RECOVERY_COLOUR, Part.BATTERY, Part.MOTOR)
            run(RECOVERY_COLOUR, Part.CABLE, -1f); run(RECOVERY_COLOUR, Part.SHAFT, -1f)
        }
        Drive.ENGINE -> {
            light(ENGINE_COLOUR, Part.ENGINE, Part.MOTOR)
            run(ENGINE_COLOUR, Part.SHAFT, 1f)
        }
        Drive.CHARGING -> {
            light(ENGINE_COLOUR, Part.ENGINE, Part.MOTOR)
            light(ELECTRIC_COLOUR, Part.BATTERY)
            run(ELECTRIC_COLOUR, Part.CABLE, -1f)
        }
        Drive.READY, Drive.UNKNOWN -> Unit
    }
    return looks
}

/** Moves [from] towards [to], covering the same share of what is left in equal times. */
internal fun ease(from: Float, to: Float, rate: Float, dt: Float): Float =
    to + (from - to) * exp(-rate * dt)

/** Degrees to turn from one heading to another by the shorter way round, from -180 to 180. */
internal fun shortestTurn(from: Float, to: Float): Float {
    var d = (to - from) % 360f
    if (d > 180f) d -= 360f
    if (d < -180f) d += 360f
    return d
}
