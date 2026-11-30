package com.ct200h.launcher.status

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Whether the unit currently has a network that offers internet. */
class Connectivity(context: Context) {

    private val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val _online = MutableStateFlow(current())
    val online: StateFlow<Boolean> = _online
    private var registered = false

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) { _online.value = current() }
        override fun onLost(network: Network) { _online.value = current() }
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            _online.value = current()
        }
    }

    fun start() {
        if (registered) return
        try {
            manager.registerDefaultNetworkCallback(callback)
            registered = true
        } catch (e: Exception) { }
        _online.value = current()
    }

    fun stop() {
        if (!registered) return
        try { manager.unregisterNetworkCallback(callback) } catch (e: Exception) { }
        registered = false
    }

    private fun current(): Boolean = try {
        // joined to a network is not enough: a hotspot with no data would count. Validated means it really reaches the internet
        manager.getNetworkCapabilities(manager.activeNetwork)?.let {
            it.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) && it.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } == true
    } catch (e: Exception) {
        false
    }
}
