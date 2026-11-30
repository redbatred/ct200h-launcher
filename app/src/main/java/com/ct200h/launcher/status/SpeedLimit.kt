package com.ct200h.launcher.status

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * The question put to OpenStreetMap's public Overpass service: which roads within 30 metres
 * have a posted limit. The position is rounded to about ten metres before it is sent.
 */
internal fun speedLimitUrl(lat: Double, lon: Double): String {
    val at = String.format(Locale.US, "%.4f,%.4f", lat, lon)
    val query = "[out:json][timeout:5];way(around:30,$at)[highway][maxspeed];out tags 3;"
    return "https://overpass-api.de/api/interpreter?data=" + URLEncoder.encode(query, "UTF-8")
}

/** The first numeric limit in the answer, in km/h. Null when there is none or the answer is unusable. */
internal fun parseSpeedLimit(json: String): Int? = runCatching {
    Json.parseToJsonElement(json).jsonObject["elements"]!!.jsonArray.firstNotNullOfOrNull { road ->
        val text = road.jsonObject["tags"]?.jsonObject?.get("maxspeed")?.jsonPrimitive?.content ?: return@firstNotNullOfOrNull null
        val number = text.trim().takeWhile { it.isDigit() }.toIntOrNull() ?: return@firstNotNullOfOrNull null
        if (text.contains("mph")) (number * 1.609344).roundToInt() else number
    }
}.getOrNull()

/** Whether the car has moved far enough (about 120 m) from where the limit was last asked for. */
internal fun movedEnough(last: Pair<Double, Double>?, lat: Double, lon: Double): Boolean {
    if (last == null) return true
    val north = (lat - last.first) * 111_320.0
    val east = (lon - last.second) * 111_320.0 * cos(Math.toRadians(lat))
    return hypot(north, east) > 120.0
}

internal fun speedText(kmh: Double?): String = kmh?.roundToInt()?.toString() ?: "--"

/** Over the limit by more than a needle's width. */
internal fun overLimit(kmh: Double?, limit: Int?): Boolean = kmh != null && limit != null && kmh > limit + 3

/** Keeps the posted limit for the road the car is on, asking again as it moves. */
class SpeedLimitRepository(private val scope: CoroutineScope) {
    private val _limit = MutableStateFlow<Int?>(null)
    val limit: StateFlow<Int?> = _limit
    private var asked: Pair<Double, Double>? = null
    private var job: Job? = null

    fun update(fix: Fix?, online: Boolean) {
        if (fix == null || !online) return
        if (job?.isActive == true || !movedEnough(asked, fix.lat, fix.lon)) return
        asked = fix.lat to fix.lon
        job = scope.launch {
            val answer = withContext(Dispatchers.IO) {
                runCatching {
                    val c = URL(speedLimitUrl(fix.lat, fix.lon)).openConnection() as HttpURLConnection
                    c.connectTimeout = 6000; c.readTimeout = 6000
                    c.setRequestProperty("User-Agent", "car-home-screen")
                    try { if (c.responseCode == 200) c.inputStream.bufferedReader().readText() else null } finally { c.disconnect() }
                }.getOrNull()
            }
            // an unanswered question keeps the last known limit; an answer with no limit clears it
            if (answer != null) _limit.value = parseSpeedLimit(answer)
        }
    }
}
