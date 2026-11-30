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

/** Outside temperature at the car's position. Null whenever it is not known. */
class WeatherRepository(private val fix: StateFlow<Fix?>, scope: CoroutineScope) {

    private val _celsius = MutableStateFlow<Double?>(null)
    val celsius: StateFlow<Double?> = _celsius

    init {
        scope.launch {
            fix.filterNotNull().first()
            while (true) {
                val here = fix.value
                val result = if (here == null) null else fetch(here)
                _celsius.value = result
                delay(if (result == null) RETRY_MS else REFRESH_MS)
            }
        }
    }

    private suspend fun fetch(here: Fix): Double? = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(weatherUrl(here.lat, here.lon)).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
            }
            if (connection.responseCode != 200) null
            else parseTemperature(connection.inputStream.bufferedReader().use { it.readText() })
        } catch (e: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private companion object {
        const val REFRESH_MS = 20 * 60 * 1000L
        const val RETRY_MS = 2 * 60 * 1000L
    }
}
