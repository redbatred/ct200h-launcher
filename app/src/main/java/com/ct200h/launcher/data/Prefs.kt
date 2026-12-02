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
    val touchSound: Boolean = true,
    val driveTimes: Boolean = false,
    /** Where the home and work addresses were found on the map, once looked up. */
    val homeAt: Pair<Double, Double>? = null,
    val workAt: Pair<Double, Double>? = null,
    /** What the map calls the places those addresses matched. */
    /** When the service, inspection and insurance fall due, for those the owner has set. */
    val reminders: Map<com.ct200h.launcher.car.Reminder, java.time.YearMonth> = emptyMap(),
    val homeFound: String? = null,
    val workFound: String? = null,
)

private val Context.store by preferencesDataStore("launcher")
private const val SEP = "\u0001"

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
    private val touchSoundKey = booleanPreferencesKey("touch_sound")
    private val driveTimesKey = booleanPreferencesKey("drive_times")
    private fun dueKey(kind: com.ct200h.launcher.car.Reminder) = stringPreferencesKey("due_" + kind.name.lowercase())
    private fun atKey(isHome: Boolean) = stringPreferencesKey(if (isHome) "home_at" else "work_at")

    /** A stored position counts only for the address it was looked up for. */
    private fun at(stored: String?, address: String): Pair<Double, Double>? {
        val parts = stored?.split(SEP) ?: return null
        if (parts.size != 4 || parts[3] != address) return null
        return (parts[0].toDoubleOrNull() ?: return null) to (parts[1].toDoubleOrNull() ?: return null)
    }
    private fun found(stored: String?, address: String): String? =
        stored?.split(SEP)?.takeIf { it.size == 4 && it[3] == address }?.get(2)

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
                touchSound = p[touchSoundKey] ?: true,
                driveTimes = p[driveTimesKey] ?: false,
                reminders = com.ct200h.launcher.car.Reminder.entries.mapNotNull { k -> p[dueKey(k)]?.let { com.ct200h.launcher.car.parseDue(it) }?.let { k to it } }.toMap(),
                homeAt = at(p[atKey(true)], p[homeKey].orEmpty()),
                workAt = at(p[atKey(false)], p[workKey].orEmpty()),
                homeFound = found(p[atKey(true)], p[homeKey].orEmpty()),
                workFound = found(p[atKey(false)], p[workKey].orEmpty()),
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
    suspend fun setDue(kind: com.ct200h.launcher.car.Reminder, due: java.time.YearMonth?) {
        context.store.edit { if (due == null) it.remove(dueKey(kind)) else it[dueKey(kind)] = com.ct200h.launcher.car.storeDue(due) }
    }
    suspend fun setDriveTimes(on: Boolean) { context.store.edit { it[driveTimesKey] = on } }
    suspend fun setPlaceAt(isHome: Boolean, address: String, lat: Double, lon: Double, label: String) {
        context.store.edit { it[atKey(isHome)] = listOf(lat, lon, label.replace(SEP, " "), address).joinToString(SEP) }
    }
    suspend fun setTouchSound(on: Boolean) { context.store.edit { it[touchSoundKey] = on } }
    suspend fun setLouderAtSpeed(on: Boolean) { context.store.edit { it[louderKey] = on } }

    suspend fun setSetupDone() {
        context.store.edit { it[setupKey] = true }
    }
}
