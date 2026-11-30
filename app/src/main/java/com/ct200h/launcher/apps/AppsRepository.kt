package com.ct200h.launcher.apps

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.drawable.Drawable
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** The launchable apps on this unit, kept current as apps are installed and removed. */
class AppsRepository(private val context: Context) {

    private val worker = Executors.newSingleThreadExecutor()
    private val _apps = MutableStateFlow<List<AppEntry>>(emptyList())
    val apps: StateFlow<List<AppEntry>> = _apps

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) = reload()
    }

    fun start() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        context.registerReceiver(receiver, filter)
        reload()
    }

    fun stop() {
        try { context.unregisterReceiver(receiver) } catch (e: IllegalArgumentException) { }
    }

    fun icon(pkg: String): Drawable? = try {
        context.packageManager.getApplicationIcon(pkg)
    } catch (e: Exception) {
        null
    }

    fun label(pkg: String): String? = _apps.value.firstOrNull { it.pkg == pkg }?.label

    /** Reading every app's name is slow on a cold unit, so it never runs on the main thread. */
    private fun reload() {
        worker.execute {
            try { _apps.value = load() } catch (e: Exception) { }
        }
    }

    private fun load(): List<AppEntry> {
        val pm = context.packageManager
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(main, 0)
            .map { AppEntry(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
            .distinctBy { it.pkg }
    }
}
