package com.ct200h.launcher.status

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class Fix(val lat: Double, val lon: Double, val bearing: Float?, val speedKmh: Double? = null)

/** The car's position from the unit's own GPS. Uses no Google services. */
class LocationRepository(private val context: Context) {

    private val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val _fix = MutableStateFlow<Fix?>(null)
    val fix: StateFlow<Fix?> = _fix
    private var running = false

    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) = accept(location)
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
        @Deprecated("Required on older Android versions")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    }

    fun hasPermission(): Boolean =
        context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun start() {
        if (running || !hasPermission()) return
        try {
            val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
                .filter { manager.allProviders.contains(it) }
            providers.mapNotNull { manager.getLastKnownLocation(it) }
                .maxByOrNull { it.time }?.let(::accept)
            providers.forEach {
                manager.requestLocationUpdates(it, 2000L, 5f, listener, Looper.getMainLooper())
            }
            running = providers.isNotEmpty()
        } catch (e: SecurityException) {
            running = false
        } catch (e: IllegalArgumentException) {
            running = false
        }
    }

    fun stop() {
        if (!running) return
        try { manager.removeUpdates(listener) } catch (e: Exception) { }
        running = false
    }

    private fun accept(location: Location) {
        _fix.value = Fix(
            lat = location.latitude,
            lon = location.longitude,
            bearing = if (location.hasBearing()) location.bearing else _fix.value?.bearing,
            speedKmh = if (location.hasSpeed()) location.speed * 3.6 else null,
        )
    }
}
