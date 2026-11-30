package com.ct200h.launcher.status

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin

/** How high the sun is above the horizon, in degrees, good to about a degree. */
internal fun sunElevationDeg(epochMs: Long, lat: Double, lon: Double): Double {
    val days = epochMs / 86_400_000.0 - 10957.5            // days since noon on 1 January 2000
    val meanLong = Math.toRadians((280.460 + 0.9856474 * days) % 360.0)
    val anomaly = Math.toRadians((357.528 + 0.9856003 * days) % 360.0)
    val ecliptic = meanLong + Math.toRadians(1.915) * sin(anomaly) + Math.toRadians(0.020) * sin(2 * anomaly)
    val tilt = Math.toRadians(23.439 - 0.0000004 * days)
    val declination = asin(sin(tilt) * sin(ecliptic))
    val rightAscension = Math.atan2(cos(tilt) * sin(ecliptic), cos(ecliptic))
    val greenwich = Math.toRadians((280.46061837 + 360.98564736629 * days) % 360.0)
    val hourAngle = greenwich + Math.toRadians(lon) - rightAscension
    val la = Math.toRadians(lat)
    return Math.toDegrees(asin(sin(la) * sin(declination) + cos(la) * cos(declination) * cos(hourAngle)))
}

/** Night starts a little before the sun reaches the horizon, when a bright screen begins to glare. */
internal fun isNight(epochMs: Long, lat: Double, lon: Double): Boolean = sunElevationDeg(epochMs, lat, lon) < 3.0

/** Window brightness: dimmed at night, and the system's own level (-1) by day. */
internal fun brightnessFor(night: Boolean): Float = if (night) 0.35f else -1f
