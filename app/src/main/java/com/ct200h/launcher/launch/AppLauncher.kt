package com.ct200h.launcher.launch

import android.content.Context
import android.content.Intent
import android.net.Uri

/** A rectangle on the screen, in pixels. */
data class Frame(val left: Int, val top: Int, val right: Int, val bottom: Int)

/**
 * The height of the bar of window buttons Android draws along the top of a windowed app. Android 14
 * always draws one, 42 density pixels tall, and tells the app to keep clear of it; older versions are
 * left alone because what they draw differs from unit to unit.
 */
internal fun buttonBar(sdk: Int, density: Float): Int = if (sdk >= 34) Math.round(42 * density) else 0

/** The same frame made taller at the top by [by], for a window whose top strip is hidden. */
internal fun Frame.raised(by: Int): Frame = copy(top = (top - by).coerceAtLeast(0))

/** Whether a window is somewhere other than where it was put: moved or resized by more than a rounding error. */
internal fun displaced(wanted: Frame, actual: Frame, slack: Int = 3): Boolean =
    kotlin.math.abs(wanted.left - actual.left) > slack || kotlin.math.abs(wanted.top - actual.top) > slack ||
        kotlin.math.abs(wanted.right - actual.right) > slack || kotlin.math.abs(wanted.bottom - actual.bottom) > slack

/**
 * Whether an app's window is a small floating one rather than part of a full screen. A floating window
 * stands clear of both sides of the screen. A full-screen app reaches both, and an app that lays itself
 * out as two panes side by side (Android's settings do) has each pane against one side.
 */
internal fun windowed(actual: Frame, screenWidth: Int, screenHeight: Int): Boolean {
    val margin = screenWidth / 50
    return actual.left > margin && actual.right < screenWidth - margin
}

/**
 * Where the navigation app sits when it is shown inside this home screen: exactly over the
 * map card, so the music and places cards beside it, the rail and the bottom bar all stay.
 * In the same units the screens are laid out in, a hundredth of the width.
 */
internal fun navFrame(width: Int, height: Int): Frame {
    val u = width / 100.0
    return Frame(
        left = (u * 8.8).toInt(), top = (u * 6.6).toInt(),
        right = (u * 63.6).toInt(), bottom = (height - u * 8.4).toInt(),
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
        // Shown in the frame, the request must go into the window that is already there. Left to itself the
        // navigation app opens a second window, and Android moves a new window aside when it would sit
        // exactly on another, so the map would land out of its frame.
        val into = if (frame != null && windowsAllowed()) Intent.FLAG_ACTIVITY_CLEAR_TASK else 0
        return start(Intent(view).setPackage(navPkg).addFlags(into), frame) || start(view, frame)
    }

    /** Shows places matching [what] near the car in the navigation app. */
    fun searchNearby(what: String, navPkg: String, frame: Frame? = null): Boolean {
        val view = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + java.net.URLEncoder.encode(what, "UTF-8").replace("+", "%20")))
        val into = if (frame != null && windowsAllowed()) Intent.FLAG_ACTIVITY_CLEAR_TASK else 0
        return start(Intent(view).setPackage(navPkg).addFlags(into), frame) || start(view, frame)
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

    /** The apps that can show a place on a map. Only these make sense as the navigation app. */
    fun navigators(): Set<String> = runCatching {
        context.packageManager.queryIntentActivities(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=x")), 0)
            .mapTo(mutableSetOf()) { it.activityInfo.packageName }
    }.getOrDefault(emptySet())

    /** Starts a system screen by action. False when this unit does not have it. */
    fun openSystem(action: String): Boolean = start(Intent(action))

    private fun start(intent: Intent, frame: Frame? = null): Boolean = try {
        // no slide or fade: the window should simply be there
        val options = if (frame != null && windowsAllowed()) android.app.ActivityOptions.makeCustomAnimation(context, 0, 0).apply {
            // the window reaches up past the frame by the height of Android's button bar; the home
            // screen keeps that strip covered, so the buttons are never seen
            val window = frame.raised(buttonBar(android.os.Build.VERSION.SDK_INT, context.resources.displayMetrics.density))
            launchBounds = android.graphics.Rect(window.left, window.top, window.right, window.bottom)
        }.toBundle().apply {
            // the public kit has no call for this, but Android reads it from the options it is handed: a free window.
            // (Keeping it above the home screen was tried; Android then gives no way to put it away again.)
            putInt("android.activity.windowingMode", 5)
        } else null
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), options)
        true
    } catch (e: Exception) {
        false
    }
}
