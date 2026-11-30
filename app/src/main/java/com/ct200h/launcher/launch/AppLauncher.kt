package com.ct200h.launcher.launch

import android.content.Context
import android.content.Intent
import android.net.Uri

/** A rectangle on the screen, in pixels. */
data class Frame(val left: Int, val top: Int, val right: Int, val bottom: Int)

/**
 * Where the navigation app sits when it is shown inside this home screen: everything between
 * the rail, the line with the date and clock, the right margin and the bottom bar. In the
 * same units the screens are laid out in, a hundredth of the width.
 */
internal fun navFrame(width: Int, height: Int): Frame {
    val u = width / 100.0
    return Frame(
        left = (u * 8.8).toInt(), top = (u * 5.6).toInt(),
        right = (width - u * 2.6).toInt(), bottom = (height - u * 8.4).toInt(),
    )
}

/** Opens other apps. Every method reports failure instead of throwing. */
class AppLauncher(private val context: Context) {

    fun open(pkg: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        return start(intent)
    }

    /** [frame] set means: show the app as a window in that part of the screen, where the unit allows windows. */
    fun open(pkg: String, frame: Frame?): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        return start(intent, frame)
    }

    fun navigateTo(address: String, navPkg: String, frame: Frame? = null): Boolean {
        val uri = navigationUri(address, navPkg) ?: return false
        val view = Intent(Intent.ACTION_VIEW, Uri.parse(uri))
        return start(Intent(view).setPackage(navPkg), frame) || start(view, frame)
    }

    /** Whether this unit can show an app in a window over the home screen. */
    fun windowsAllowed(): Boolean =
        context.packageManager.hasSystemFeature("android.software.freeform_window_management") ||
            android.provider.Settings.Global.getInt(context.contentResolver, "enable_freeform_support", 0) == 1

    fun installedPackages(): Set<String> {
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return context.packageManager.queryIntentActivities(main, 0)
            .mapTo(mutableSetOf()) { it.activityInfo.packageName }
    }

    /** Starts a system screen by action. False when this unit does not have it. */
    fun openSystem(action: String): Boolean = start(Intent(action))

    private fun start(intent: Intent, frame: Frame? = null): Boolean = try {
        val options = if (frame != null && windowsAllowed()) android.app.ActivityOptions.makeBasic().apply {
            launchBounds = android.graphics.Rect(frame.left, frame.top, frame.right, frame.bottom)
            // ask for a free window; the method is not in the public kit, so it is called by name and may be absent
            runCatching { javaClass.getMethod("setLaunchWindowingMode", Int::class.javaPrimitiveType).invoke(this, 5) }
        }.toBundle() else null
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), options)
        true
    } catch (e: Exception) {
        false
    }
}
