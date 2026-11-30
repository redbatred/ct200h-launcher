package com.ct200h.launcher.ui.car

import com.ct200h.launcher.car.Drive
import kotlin.math.exp

/**
 * The parts drawn inside the 3D car. The names match the objects in the model file.
 * [bands] is how many bands of running light fit along the part; zero for parts that only glow.
 */
enum class Part(val node: String, val bands: Float = 0f) {
    BATTERY("battery"), CABLE("cable", 7f), INVERTER("inverter"), MOTOR("motor"), SHAFT("shaft", 2f),
    ENGINE("engine"), EXHAUST("exhaust", 6f), TANK("tank"), FUEL("fuel", 8f), BRAKES("brakes"),
    RADIATOR("radiator"), COOLANT("coolant", 5f), INTAKE("intake", 4f)
}

/** A colour as linear red, green, blue. */
data class Rgb(val r: Float, val g: Float, val b: Float)

/**
 * How one part is drawn: its [colour], how brightly it glows ([power]), and whether light
 * runs along it. [flow] is the speed of that light in bands per second: positive runs from
 * the battery end towards the wheels, negative runs back, zero is a steady glow.
 */
data class Look(val colour: Rgb, val power: Float, val flow: Float = 0f)

internal val ELECTRIC_COLOUR = Rgb(0.10f, 0.38f, 1.00f)
internal val RECOVERY_COLOUR = Rgb(0.06f, 0.85f, 0.50f)
internal val ENGINE_COLOUR = Rgb(1.00f, 0.34f, 0.10f)
internal val FUEL_COLOUR = Rgb(1.00f, 0.62f, 0.14f)
internal val COOLANT_COLOUR = Rgb(0.10f, 0.72f, 0.95f)
internal val AIR_COLOUR = Rgb(0.78f, 0.84f, 0.92f)
internal val IDLE = Look(Rgb(0.55f, 0.60f, 0.70f), 0.85f)

private const val BRIGHT = 1.2f
private const val SOFT = 0.95f
/** Engine heat is a deep orange, a little dimmer than the electric blue so it reads as warm rather than loud. */
private const val ENGINE_GLOW = 1.15f
private const val SPEED = 0.8f

internal fun looksFor(drive: Drive): Map<Part, Look> {
    val looks = Part.entries.associateWith { IDLE }.toMutableMap()
    fun light(colour: Rgb, vararg parts: Part, power: Float = BRIGHT) = parts.forEach { looks[it] = Look(colour, power) }
    fun run(colour: Rgb, part: Part, direction: Float, power: Float = BRIGHT) {
        looks[part] = Look(colour, power, SPEED * direction)
    }
    fun burnFuel() {
        light(FUEL_COLOUR, Part.TANK, power = SOFT)
        run(FUEL_COLOUR, Part.FUEL, 1f)
        light(ENGINE_COLOUR, Part.ENGINE, power = ENGINE_GLOW)
        run(ENGINE_COLOUR, Part.EXHAUST, 1f, SOFT)
        // air in, and coolant round to the radiator, whenever the engine turns
        run(AIR_COLOUR, Part.INTAKE, 1f, SOFT)
        run(COOLANT_COLOUR, Part.COOLANT, 1f, SOFT)
        light(COOLANT_COLOUR, Part.RADIATOR, power = SOFT)
    }
    when (drive) {
        Drive.ELECTRIC -> {
            light(ELECTRIC_COLOUR, Part.BATTERY, Part.INVERTER, Part.MOTOR)
            run(ELECTRIC_COLOUR, Part.CABLE, 1f); run(ELECTRIC_COLOUR, Part.SHAFT, 1f)
        }
        Drive.REGEN -> {
            light(RECOVERY_COLOUR, Part.BRAKES, Part.MOTOR, Part.INVERTER, Part.BATTERY)
            run(RECOVERY_COLOUR, Part.SHAFT, -1f); run(RECOVERY_COLOUR, Part.CABLE, -1f)
        }
        Drive.ENGINE -> {
            burnFuel()
            light(ENGINE_COLOUR, Part.MOTOR, power = ENGINE_GLOW)
            run(ENGINE_COLOUR, Part.SHAFT, 1f, SOFT)
        }
        Drive.CHARGING -> {
            burnFuel()
            light(ENGINE_COLOUR, Part.MOTOR, power = ENGINE_GLOW)
            light(ELECTRIC_COLOUR, Part.INVERTER, Part.BATTERY)
            run(ELECTRIC_COLOUR, Part.CABLE, -1f)
        }
        Drive.READY, Drive.UNKNOWN -> Unit
    }
    return looks
}

/** The share of the battery's cells to light: its charge, or all of them when that is unknown. */
internal fun cellsLit(batteryPct: Double?): Float = ((batteryPct ?: 100.0) / 100.0).coerceIn(0.0, 1.0).toFloat()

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

private const val TYRE_RADIUS_M = 0.33f
private const val STEP = 0.09f

/** How fast the wheels turn, in degrees a second, at a road speed. */
internal fun wheelTurnRate(speedKmh: Double?): Float {
    val metresPerSecond = ((speedKmh ?: 0.0) / 3.6).toFloat().coerceAtLeast(0f)
    return metresPerSecond / (2f * Math.PI.toFloat() * TYRE_RADIUS_M) * 360f
}

/** A road speed to show for each mode while no car is connected. */
internal fun previewSpeed(drive: Drive): Double = when (drive) {
    Drive.ELECTRIC -> 30.0
    Drive.ENGINE -> 60.0
    Drive.REGEN -> 22.0
    Drive.CHARGING, Drive.READY, Drive.UNKNOWN -> 0.0
}

/**
 * How long, in seconds, a part waits before taking up a new mode's look, so the light
 * travels along the path the energy takes instead of everything changing at once.
 */
internal fun lightDelay(drive: Drive, part: Part): Float {
    val path = when (drive) {
        Drive.ELECTRIC -> listOf(Part.BATTERY, Part.CABLE, Part.INVERTER, Part.MOTOR, Part.SHAFT)
        Drive.REGEN -> listOf(Part.BRAKES, Part.SHAFT, Part.MOTOR, Part.INVERTER, Part.CABLE, Part.BATTERY)
        Drive.ENGINE -> listOf(Part.TANK, Part.FUEL, Part.INTAKE, Part.ENGINE, Part.EXHAUST, Part.COOLANT, Part.RADIATOR, Part.MOTOR, Part.SHAFT)
        Drive.CHARGING -> listOf(Part.TANK, Part.FUEL, Part.INTAKE, Part.ENGINE, Part.EXHAUST, Part.COOLANT, Part.RADIATOR, Part.MOTOR, Part.INVERTER, Part.CABLE, Part.BATTERY)
        Drive.READY, Drive.UNKNOWN -> emptyList()
    }
    return (path.indexOf(part).coerceAtLeast(0)) * STEP
}

/**
 * How much faster or slower the running light moves with road speed: slow when the car is
 * creeping or stopped, quicker on the open road, never frozen and never frantic.
 */
internal fun flowPace(speedKmh: Double?): Float = (0.65f + ((speedKmh ?: 0.0) / 90.0).toFloat()).coerceIn(0.65f, 1.6f)

/** Smooth start and stop for a move that runs from 0 to 1. */
internal fun settle(t: Float): Float { val x = t.coerceIn(0f, 1f); return 1f - (1f - x) * (1f - x) * (1f - x) }
