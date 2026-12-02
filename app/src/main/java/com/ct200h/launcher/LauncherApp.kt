package com.ct200h.launcher

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import com.ct200h.launcher.launch.shouldRevive

private const val STORE = "alive"
private const val SHOWING = "showing"

/**
 * Keeps the unit from being left on a black screen. If this app's process ends while the home
 * screen is showing (a crash, the unit short of memory, an update being installed), Android does not
 * always open it again. Whenever the process starts for any reason, this looks at whether the home
 * screen was showing when it last ran, and if so opens it.
 */
class LauncherApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val main = Handler(Looper.getMainLooper())
        // more than once: the unit may be too busy to take the first request just after a restart
        for (wait in longArrayOf(400, 3000, 8000)) main.postDelayed(::reviveIfNeeded, wait)
    }

    private fun reviveIfNeeded() {
        val wasShowing = getSharedPreferences(STORE, Context.MODE_PRIVATE).getBoolean(SHOWING, false)
        if (!shouldRevive(wasShowing, alive = MainActivity.current != null)) return
        runCatching {
            startActivity(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setClass(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                    .putExtra(REVIVED, true),
            )
        }
    }

    companion object {
        /** Marks a home screen opened by this safeguard, which should return quietly, with no launch animation. */
        const val REVIVED = "revived"

        /** Notes whether the home screen is on the display, to be read back if the process ends. */
        fun showing(context: Context, yes: Boolean) {
            context.getSharedPreferences(STORE, Context.MODE_PRIVATE).edit().putBoolean(SHOWING, yes).apply()
        }
    }
}

/** Starts the process after an update is installed, which is all [LauncherApp] needs to bring the screen back. */
class UpdatedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Unit
}
