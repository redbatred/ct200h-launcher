package com.ct200h.launcher.status

import java.util.Locale
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

fun weatherUrl(lat: Double, lon: Double): String =
    String.format(
        Locale.US,
        "https://api.open-meteo.com/v1/forecast?latitude=%.2f&longitude=%.2f&current=temperature_2m",
        lat, lon,
    )

/** The current temperature in Celsius from an Open-Meteo response, or null if it cannot be read. */
fun parseTemperature(json: String): Double? = try {
    val value = Json.parseToJsonElement(json).jsonObject["current"]
        ?.jsonObject?.get("temperature_2m")?.jsonPrimitive
    if (value == null || value.isString) null else value.doubleOrNull
} catch (e: Exception) {
    null
}
