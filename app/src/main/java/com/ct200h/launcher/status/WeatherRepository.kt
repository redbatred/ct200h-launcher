package com.ct200h.launcher.status

import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A temperature and the wall clock time it was read. */
data class Reading(val celsius: Double, val atMs: Long, val sky: String? = null)

/** Outside temperature at the car's position. Null whenever it is not known. */
class WeatherRepository(private val fix: StateFlow<Fix?>, scope: CoroutineScope) {

    private val _reading = MutableStateFlow<Reading?>(null)
    val reading: StateFlow<Reading?> = _reading

    init {
        scope.launch {
            fix.filterNotNull().first()
            var lastAttemptMs = 0L
            while (true) {
                // Compared against the wall clock, so a unit waking from sleep refreshes at once.
                val now = System.currentTimeMillis()
                val age = now - (_reading.value?.atMs ?: 0L)
                val sinceAttempt = now - lastAttemptMs
                val due = age !in 0..REFRESH_MS && sinceAttempt !in 0..RETRY_MS
                val here = fix.value
                if (due && here != null) {
                    lastAttemptMs = now
                    fetch(here)?.let { (celsius, sky) -> _reading.value = Reading(celsius, System.currentTimeMillis(), sky) }
                }
                delay(CHECK_MS)
            }
        }
    }

    private suspend fun fetch(here: Fix): Pair<Double, String?>? = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(weatherUrl(here.lat, here.lon)).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
            }
            if (connection.responseCode != 200) null
            else connection.inputStream.bufferedReader().use { it.readText() }.let { body -> parseTemperature(body)?.let { it to parseSky(body) } }
        } catch (e: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private companion object {
        const val REFRESH_MS = 20 * 60 * 1000L
        const val RETRY_MS = 30 * 1000L
        const val CHECK_MS = 10 * 1000L
    }
}
