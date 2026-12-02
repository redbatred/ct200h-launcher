package com.ct200h.launcher.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ct200h.launcher.launch.GOOGLE_MAPS
import com.ct200h.launcher.launch.Slot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

data class Place(val label: String, val address: String)

data class Settings(
    val slots: Map<Slot, String> = mapOf(Slot.MUSIC to "com.spotify.music", Slot.NAV to GOOGLE_MAPS),
    val home: Place = Place("Home", ""),
    val work: Place = Place("Work", ""),
    val hidden: Set<String> = emptySet(),
    val setupDone: Boolean = false,
    val plugAddress: String? = null,
    val plugName: String? = null,
    val trips: List<com.ct200h.launcher.car.PastTrip> = emptyList(),
    val nightDim: Boolean = true,
    val speedLimit: Boolean = true,
    val louderAtSpeed: Boolean = false,
)

private val Context.store by preferencesDataStore("launcher")

class Prefs(private val context: Context) {

    private fun slotKey(slot: Slot) = stringPreferencesKey("slot_" + slot.name.lowercase())
    private val homeKey = stringPreferencesKey("home_address")
    private val workKey = stringPreferencesKey("work_address")
    private val hiddenKey = stringSetPreferencesKey("hidden")
    private val setupKey = booleanPreferencesKey("setup_done")
    private val plugAddressKey = stringPreferencesKey("plug_address")
    private val plugNameKey = stringPreferencesKey("plug_name")
    private val tripsKey = stringPreferencesKey("trips")
    private val nightDimKey = booleanPreferencesKey("night_dim")
    private val speedLimitKey = booleanPreferencesKey("speed_limit")
    private val louderKey = booleanPreferencesKey("louder_at_speed")

    val settings: Flow<Settings> = context.store.data
        .catch { emit(emptyPreferences()) }
        .map { p ->
            val defaults = Settings()
            val slots = defaults.slots.toMutableMap()
            Slot.entries.forEach { s -> p[slotKey(s)]?.let { slots[s] = it } }
            Settings(
                slots = slots,
                home = Place("Home", p[homeKey].orEmpty()),
                work = Place("Work", p[workKey].orEmpty()),
                hidden = p[hiddenKey].orEmpty(),
                setupDone = p[setupKey] ?: false,
                plugAddress = p[plugAddressKey],
                plugName = p[plugNameKey],
                trips = com.ct200h.launcher.car.decodeTrips(p[tripsKey]),
                nightDim = p[nightDimKey] ?: true,
                speedLimit = p[speedLimitKey] ?: true,
                louderAtSpeed = p[louderKey] ?: false,
            )
        }

    suspend fun setSlot(slot: Slot, pkg: String) {
        context.store.edit { it[slotKey(slot)] = pkg }
    }

    suspend fun setPlace(isHome: Boolean, address: String) {
        context.store.edit { it[if (isHome) homeKey else workKey] = address.trim() }
    }

    suspend fun setHidden(pkg: String, hidden: Boolean) {
        context.store.edit {
            val current = it[hiddenKey].orEmpty()
            it[hiddenKey] = if (hidden) current + pkg else current - pkg
        }
    }

    suspend fun setPlug(address: String, name: String) {
        context.store.edit { it[plugAddressKey] = address; it[plugNameKey] = name }
    }

    /** Adds a finished trip to the history, if it is long enough to count. */
    suspend fun addTrip(trip: com.ct200h.launcher.car.Trip, nowMs: Long) {
        context.store.edit { p ->
            p[tripsKey] = com.ct200h.launcher.car.encodeTrips(
                com.ct200h.launcher.car.logTrip(com.ct200h.launcher.car.decodeTrips(p[tripsKey]), trip, nowMs),
            )
        }
    }

    suspend fun setNightDim(on: Boolean) { context.store.edit { it[nightDimKey] = on } }
    suspend fun setSpeedLimit(on: Boolean) { context.store.edit { it[speedLimitKey] = on } }
    suspend fun setLouderAtSpeed(on: Boolean) { context.store.edit { it[louderKey] = on } }

    suspend fun setSetupDone() {
        context.store.edit { it[setupKey] = true }
    }
}
