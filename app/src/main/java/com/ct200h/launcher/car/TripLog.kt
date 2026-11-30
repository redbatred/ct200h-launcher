package com.ct200h.launcher.car

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlin.math.roundToInt

/** A finished trip, as kept in the history. */
@Serializable
data class PastTrip(val endedAtMs: Long, val km: Double, val minutes: Int, val l100: Double?)

private const val KEEP = 6
private const val IDLE_ENDS_TRIP_MS = 5 * 60_000L

/** A trip shorter than this is moving the car on the drive, not a journey. */
internal fun worthKeeping(trip: Trip): Boolean = trip.distanceKm >= 0.3

/** Standing still this long ends the trip. */
internal fun tripOver(idleMs: Long): Boolean = idleMs >= IDLE_ENDS_TRIP_MS

/** The history with [trip] added at the front, if it is worth keeping. Only the newest few stay. */
internal fun logTrip(history: List<PastTrip>, trip: Trip, nowMs: Long): List<PastTrip> {
    if (!worthKeeping(trip)) return history
    val past = PastTrip(
        endedAtMs = nowMs,
        km = (trip.distanceKm * 10).roundToInt() / 10.0,
        minutes = (trip.durationMs / 60_000L).toInt(),
        l100 = trip.averageL100()?.let { (it * 10).roundToInt() / 10.0 },
    )
    return (listOf(past) + history).take(KEEP)
}

internal fun encodeTrips(trips: List<PastTrip>): String = Json.encodeToString(trips)

internal fun decodeTrips(text: String?): List<PastTrip> =
    if (text == null) emptyList() else runCatching { Json.decodeFromString<List<PastTrip>>(text) }.getOrDefault(emptyList())

internal fun pastTripText(trip: PastTrip): String {
    val time = if (trip.minutes >= 60) "${trip.minutes / 60} h ${trip.minutes % 60} min" else "${trip.minutes} min"
    return "%.1f km in %s".format(java.util.Locale.US, trip.km, time)
}
