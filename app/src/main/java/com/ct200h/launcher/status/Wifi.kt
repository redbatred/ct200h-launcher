@file:Suppress("DEPRECATION")

package com.ct200h.launcher.status

import android.content.Context
import android.net.wifi.WifiConfiguration
import android.net.wifi.WifiManager

/** One network as the radio heard it. */
data class Seen(val name: String, val dbm: Int, val secured: Boolean)

/** One network as the chooser lists it. */
data class Network(val name: String, val bars: Int, val secured: Boolean, val saved: Boolean, val connected: Boolean) {
    /** What the row says under the name; it also tells the driver what a touch will do. */
    fun status(): String = when {
        connected -> "Connected"
        saved -> "Saved"
        secured -> "Needs a password"
        else -> "Open"
    }
}

/** Signal strength as one to four bars. */
fun bars(dbm: Int): Int = when {
    dbm >= -55 -> 4
    dbm >= -67 -> 3
    dbm >= -78 -> 2
    else -> 1
}

private fun bare(name: String?) = name?.removeSurrounding("\"")

/** The list the chooser shows: each name once, the connected one first, then saved ones, then by strength. */
fun networks(seen: List<Seen>, saved: Set<String>, current: String?): List<Network> {
    val now = bare(current)
    return seen.filter { it.name.isNotBlank() }
        .groupBy { it.name }
        .map { (name, heard) ->
            val best = heard.maxBy { it.dbm }
            Triple(Network(name, bars(best.dbm), heard.any { it.secured }, name in saved || name == now, name == now), best.dbm, name)
        }
        .sortedWith(compareByDescending<Triple<Network, Int, String>> { it.first.connected }
            .thenByDescending { it.first.saved }.thenByDescending { it.second }.thenBy { it.third })
        .map { it.first }
}

/** Wi-Fi passwords are never shorter than eight characters. */
fun passwordOk(password: String) = password.length >= 8

/**
 * Reads and joins Wi-Fi networks for the launcher's own chooser. Joining a network from an app is only
 * allowed in owner mode; elsewhere [join] returns false and the caller opens Android's own screen.
 */
class WifiNetworks(context: Context) {
    private val wifi = context.applicationContext.getSystemService(WifiManager::class.java)

    fun scan() { runCatching { wifi.startScan() } }

    fun list(): List<Network> = runCatching {
        val seen = wifi.scanResults.orEmpty().map { r ->
            val caps = r.capabilities.orEmpty()
            Seen(r.SSID.orEmpty(), r.level, listOf("WPA", "WEP", "SAE", "PSK", "EAP").any { it in caps })
        }
        val saved = runCatching { wifi.configuredNetworks.orEmpty().mapNotNull { bare(it.SSID) }.toSet() }.getOrDefault(emptySet())
        val current = wifi.connectionInfo?.takeIf { it.networkId != -1 }?.ssid
        networks(seen, saved, current)
    }.getOrDefault(emptyList())

    /** Joins [name]; a saved network needs no password. False if the unit would not take it. */
    fun join(name: String, password: String?): Boolean = runCatching {
        val known = wifi.configuredNetworks.orEmpty().firstOrNull { bare(it.SSID) == name }?.networkId
        val id = known ?: wifi.addNetwork(WifiConfiguration().apply {
            SSID = "\"$name\""
            if (password.isNullOrEmpty()) allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE)
            else preSharedKey = "\"$password\""
        })
        if (id == -1) return false
        wifi.disconnect()
        wifi.enableNetwork(id, true) && wifi.reconnect()
    }.getOrDefault(false)
}
