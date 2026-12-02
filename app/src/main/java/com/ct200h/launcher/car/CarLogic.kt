package com.ct200h.launcher.car

import java.util.Locale
import kotlin.math.roundToInt

/** The latest values read from the car. Anything the car does not report stays null. */
data class CarReadings(
    val rpm: Double? = null,
    val speedKmh: Double? = null,
    val coolantC: Double? = null,
    val fuelPct: Double? = null,
    val batteryPct: Double? = null,
    val litresPerHour: Double? = null,
    /** The 12 V battery, as the plug measures it at its own socket. */
    val volts: Double? = null,
)

/** Where the power is going right now. */
enum class Drive(val label: String) {
    UNKNOWN(""),
    READY("Ready"),
    ELECTRIC("Electric drive"),
    ENGINE("Engine drive"),
    REGEN("Recovering energy"),
    CHARGING("Charging the battery"),
}

private const val ENGINE_RUNNING_RPM = 300.0
private const val MOVING_KMH = 1.0
private const val SLOWING_KMH = 0.5

/**
 * Works out the power flow from engine speed and road speed alone. It is an estimate:
 * the car's own hybrid computer knows more, but does not share it over standard readings.
 */
fun inferDrive(rpm: Double?, speedKmh: Double?, previousSpeedKmh: Double?): Drive {
    if (rpm == null || speedKmh == null) return Drive.UNKNOWN
    val engineOn = rpm > ENGINE_RUNNING_RPM
    return when {
        speedKmh < MOVING_KMH -> if (engineOn) Drive.CHARGING else Drive.READY
        engineOn -> Drive.ENGINE
        previousSpeedKmh != null && speedKmh < previousSpeedKmh - SLOWING_KMH -> Drive.REGEN
        else -> Drive.ELECTRIC
    }
}

/** Petrol burns at about 14.7 parts air to 1 part fuel, and weighs about 745 g per litre. */
private const val LITRES_PER_HOUR_PER_MAF = 3600.0 / (14.7 * 745.0)

/** Fuel use in litres per hour: the car's own figure if it gives one, else estimated from airflow. */
fun fuelLitresPerHour(fuelRate: Double?, maf: Double?, rpm: Double?): Double? = when {
    fuelRate != null -> fuelRate
    rpm != null && rpm <= ENGINE_RUNNING_RPM -> 0.0
    maf != null -> maf * LITRES_PER_HOUR_PER_MAF
    else -> null
}

/** Totals since the car was started. */
data class Trip(
    val distanceKm: Double = 0.0, val durationMs: Long = 0, val fuelL: Double? = null,
    /** Distance covered with the engine off, and the distance over which the car said either way. */
    val electricKm: Double = 0.0, val knownKm: Double = 0.0,
) {

    /**
     * Adds [dtMs] of driving. Gaps longer than [maxGapMs] (the unit was asleep) are not counted.
     * [engineOn] is null when the car is not saying whether its engine is running.
     */
    fun advance(dtMs: Long, speedKmh: Double?, litresPerHour: Double?, maxGapMs: Long = 5_000, engineOn: Boolean? = null): Trip {
        if (dtMs <= 0 || dtMs > maxGapMs) return this
        val hours = dtMs / 3_600_000.0
        val km = (speedKmh ?: 0.0) * hours
        return copy(
            distanceKm = distanceKm + km,
            durationMs = durationMs + dtMs,
            fuelL = if (litresPerHour == null) fuelL else (fuelL ?: 0.0) + litresPerHour * hours,
            electricKm = if (engineOn == false) electricKm + km else electricKm,
            knownKm = if (engineOn != null) knownKm + km else knownKm,
        )
    }

    /** The share of the trip driven with the engine off, in percent. Null until the car has reported enough to say. */
    fun electricShare(): Int? = if (knownKm < 0.5) null else (electricKm / knownKm * 100.0).roundToInt().coerceIn(0, 100)

    fun averageL100(): Double? =
        if (fuelL == null || distanceKm < 0.5) null else fuelL / distanceKm * 100.0

    fun averageSpeedKmh(): Double? =
        if (durationMs < 60_000 || distanceKm <= 0.0) null else distanceKm / (durationMs / 3_600_000.0)
}

private const val NONE = "--"

fun percentText(value: Double?): String =
    if (value == null) NONE else "${value.coerceIn(0.0, 100.0).roundToInt()}%"

fun distanceText(km: Double): String = String.format(Locale.US, "%.1f km", km)

fun durationText(ms: Long): String {
    val minutes = ms / 60_000
    return if (minutes >= 60) String.format(Locale.US, "%d h %02d min", minutes / 60, minutes % 60)
    else "$minutes min"
}

fun consumptionText(l100: Double?): String =
    if (l100 == null) NONE else String.format(Locale.US, "%.1f L/100 km", l100)

fun tempText(celsius: Double?): String = if (celsius == null) NONE else "${celsius.roundToInt()}°"

fun shareText(percent: Int?): String = if (percent == null) NONE else "$percent%"

/**
 * Whether the trip's clock should be running: the car is switched on, it is moving, or it has already
 * gone somewhere and is only waiting. A parked car with nothing begun is not timed.
 */
internal fun underWay(trip: Trip, speedKmh: Double?, carOn: Boolean): Boolean =
    carOn || (speedKmh ?: 0.0) >= MOVING_KMH || trip.distanceKm > 0.0

fun voltsText(volts: Double?): String = if (volts == null) NONE else String.format(Locale.US, "%.1f V", volts)
