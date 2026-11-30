package com.ct200h.launcher.launch

import android.content.Context
import android.content.Intent
import android.net.Uri

/** Opens other apps. Every method reports failure instead of throwing. */
class AppLauncher(private val context: Context) {

    fun open(pkg: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        return start(intent)
    }

    fun navigateTo(address: String, navPkg: String): Boolean {
        val uri = navigationUri(address, navPkg) ?: return false
        val view = Intent(Intent.ACTION_VIEW, Uri.parse(uri))
        return start(Intent(view).setPackage(navPkg)) || start(view)
    }

    fun installedPackages(): Set<String> {
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return context.packageManager.queryIntentActivities(main, 0)
            .mapTo(mutableSetOf()) { it.activityInfo.packageName }
    }

    /** Starts a system screen by action. False when this unit does not have it. */
    fun openSystem(action: String): Boolean = start(Intent(action))

    private fun start(intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: Exception) {
        false
    }
}
