package com.ct200h.launcher.status

import java.util.Locale
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

fun weatherUrl(lat: Double, lon: Double): String =
    String.format(
        Locale.US,
        "https://api.open-meteo.com/v1/forecast?latitude=%.2f&longitude=%.2f&current=temperature_2m,weather_code",
        lat, lon,
    )

private const val MAX_AGE_MS = 30 * 60 * 1000L

/**
 * A temperature reading is only worth showing for half an hour. After the unit has been
 * asleep, or after its clock jumps, an old reading is hidden until a new one arrives.
 */
fun freshTemp(celsius: Double?, fetchedAtMs: Long, nowMs: Long): Double? =
    if (celsius != null && nowMs - fetchedAtMs in 0..MAX_AGE_MS) celsius else null

/** The current temperature in Celsius from an Open-Meteo response, or null if it cannot be read. */
fun parseTemperature(json: String): Double? = try {
    val value = Json.parseToJsonElement(json).jsonObject["current"]
        ?.jsonObject?.get("temperature_2m")?.jsonPrimitive
    if (value == null || value.isString) null else value.doubleOrNull
} catch (e: Exception) {
    null
}

/**
 * What is falling or hanging in the air, from the same response, as one plain word. Clear and cloudy
 * skies give null: only weather that changes how you drive is worth a word on the screen.
 */
fun parseSky(json: String): String? = try {
    val code = Json.parseToJsonElement(json).jsonObject["current"]?.jsonObject?.get("weather_code")?.jsonPrimitive?.doubleOrNull?.toInt()
    when (code) {
        45, 48 -> "Fog"
        56, 57, 66, 67 -> "Freezing rain"
        in 51..55, in 61..65, in 80..82 -> "Rain"
        in 71..77, 85, 86 -> "Snow"
        in 95..99 -> "Storm"
        else -> null
    }
} catch (e: Exception) {
    null
}
