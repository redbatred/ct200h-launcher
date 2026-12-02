package com.ct200h.launcher.status

import com.ct200h.launcher.data.Place
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The question put to OpenStreetMap's public address search: where is this address. */
internal fun geocodeUrl(address: String): String =
    "https://nominatim.openstreetmap.org/search?format=json&limit=1&q=" + URLEncoder.encode(address, "UTF-8")

/** Where an address was found, and what the map calls the place that matched, so the owner can see it is the right one. */
data class Found(val lat: Double, val lon: Double, val label: String)

/** The first match, or null when the address is not known. */
internal fun parseGeocode(json: String): Found? = runCatching {
    val first = Json.parseToJsonElement(json).jsonArray.firstOrNull()?.jsonObject ?: return null
    val lat = first["lat"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: return null
    val lon = first["lon"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: return null
    val name = first["display_name"]?.jsonPrimitive?.content.orEmpty().split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(2).joinToString(", ")
    Found(lat, lon, name)
}.getOrNull()

/**
 * The second question, for an address the first service does not know: a search by name (a school, a
 * bank, a shop) on the public Photon service, looking near the car first. The car's position is
 * rounded to about ten kilometres before it is sent.
 */
internal fun placeSearchUrl(text: String, nearLat: Double, nearLon: Double): String =
    "https://photon.komoot.io/api/?limit=1&q=" + URLEncoder.encode(text, "UTF-8") + String.format(Locale.US, "&lat=%.1f&lon=%.1f", nearLat, nearLon)

internal fun parsePlaceSearch(json: String): Found? = runCatching {
    val first = Json.parseToJsonElement(json).jsonObject["features"]?.jsonArray?.firstOrNull()?.jsonObject ?: return null
    val at = first["geometry"]?.jsonObject?.get("coordinates")?.jsonArray ?: return null
    val p = first["properties"]?.jsonObject
    fun text(key: String) = p?.get(key)?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
    val name = text("name") ?: listOfNotNull(text("street"), text("housenumber")).joinToString(" ")
    Found(at[1].jsonPrimitive.doubleOrNull ?: return null, at[0].jsonPrimitive.doubleOrNull ?: return null, listOfNotNull(name.takeIf { it.isNotBlank() }, text("city")).joinToString(", "))
}.getOrNull()

/**
 * The question put to the public OSRM routing service: how long is the drive between two points.
 * Positions are rounded to about a hundred metres before they are sent.
 */
internal fun routeUrl(fromLat: Double, fromLon: Double, toLat: Double, toLon: Double): String =
    String.format(Locale.US, "https://router.project-osrm.org/route/v1/driving/%.3f,%.3f;%.3f,%.3f?overview=false", fromLon, fromLat, toLon, toLat)

/** The drive in seconds, without traffic. Null when there is no route or the answer is unusable. */
internal fun parseRouteSeconds(json: String): Double? = runCatching {
    Json.parseToJsonElement(json).jsonObject["routes"]?.jsonArray?.firstOrNull()?.jsonObject?.get("duration")?.jsonPrimitive?.doubleOrNull
}.getOrNull()

internal fun driveTimeText(seconds: Double?): String? {
    if (seconds == null) return null
    val minutes = ceil(seconds / 60.0).toInt().coerceAtLeast(1)
    return if (minutes >= 60) String.format(Locale.US, "%d h %02d min", minutes / 60, minutes % 60) else "$minutes min"
}

private const val AGAIN_AFTER_MS = 5 * 60_000L
private const val NOT_WITHIN_MS = 60_000L
private const val MOVED_M = 500.0

/** Whether to ask for drive times again: after five minutes, or sooner once the car has moved half a kilometre. */
internal fun routeDue(askedAt: Pair<Double, Double>?, askedMs: Long, lat: Double, lon: Double, nowMs: Long): Boolean {
    if (askedAt == null) return true
    val since = nowMs - askedMs
    if (since !in 0..AGAIN_AFTER_MS) return true
    if (since < NOT_WITHIN_MS) return false
    val north = (lat - askedAt.first) * 111_320.0
    val east = (lon - askedAt.second) * 111_320.0 * cos(Math.toRadians(lat))
    return hypot(north, east) > MOVED_M
}

/**
 * How long the drive to Home and to Work would take from where the car is now. Off unless the owner
 * switches it on, because it means sending the two addresses and the car's rough position to public
 * OpenStreetMap services. Each address is looked up once and then remembered.
 *
 * @param remember stores where an address was found, so it is never looked up again
 */
class DriveTimes(private val scope: CoroutineScope, private val remember: (isHome: Boolean, address: String, found: Found) -> Unit) {
    private val _times = MutableStateFlow<Map<Boolean, Double>>(emptyMap())
    /** Seconds to drive to Home (true) and Work (false); a place with no answer is absent. */
    val times: StateFlow<Map<Boolean, Double>> = _times
    private var askedAt: Pair<Double, Double>? = null
    private var askedMs = 0L
    private var askedFor = ""
    private val notFound = mutableSetOf<String>()
    private val _missing = MutableStateFlow<Set<String>>(emptySet())
    /** Addresses neither service could place on the map. */
    val missing: StateFlow<Set<String>> = _missing
    private var job: Job? = null

    fun update(on: Boolean, fix: Fix?, online: Boolean, home: Place, homeAt: Pair<Double, Double>?, work: Place, workAt: Pair<Double, Double>?) {
        if (!on) { _times.value = emptyMap(); askedAt = null; return }
        if (fix == null || !online || job?.isActive == true) return
        val addresses = home.address + "|" + work.address
        val now = System.currentTimeMillis()
        if (addresses == askedFor && !routeDue(askedAt, askedMs, fix.lat, fix.lon, now)) return
        askedAt = fix.lat to fix.lon; askedMs = now; askedFor = addresses
        job = scope.launch {
            val found = mutableMapOf<Boolean, Double>()
            for ((isHome, place, known) in listOf(Triple(true, home, homeAt), Triple(false, work, workAt))) {
                if (place.address.isBlank() || place.address in notFound) continue
                var at = known
                if (at == null) {
                    val first = fetch(geocodeUrl(place.address))
                    delay(1100) // the address service asks for no more than one question a second
                    // no answer at all (no signal) is not the same as "not known": only the second is remembered
                    val found = first?.let(::parseGeocode)
                        ?: fetch(placeSearchUrl(place.address, fix.lat, fix.lon))?.let(::parsePlaceSearch)
                    if (found == null) { if (first != null) { notFound += place.address; _missing.value = notFound.toSet() }; continue }
                    remember(isHome, place.address, found)
                    at = found.lat to found.lon
                }
                fetch(routeUrl(fix.lat, fix.lon, at.first, at.second))?.let(::parseRouteSeconds)?.let { found[isHome] = it }
            }
            // an unanswered question keeps the last known times rather than blanking them
            if (found.isNotEmpty()) _times.value = found
        }
    }

    private suspend fun fetch(url: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 6000; c.readTimeout = 6000
            c.setRequestProperty("User-Agent", "car-home-screen")
            try { if (c.responseCode == 200) c.inputStream.bufferedReader().readText() else null } finally { c.disconnect() }
        }.getOrNull()
    }
}
