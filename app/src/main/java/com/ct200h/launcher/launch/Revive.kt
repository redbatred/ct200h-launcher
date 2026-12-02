package com.ct200h.launcher.launch

/**
 * Whether to open the home screen again by itself. Only when it was the thing on screen when its
 * process ended, and has not already come back: an app the driver has in front is never interrupted.
 */
internal fun shouldRevive(wasShowing: Boolean, alive: Boolean): Boolean = wasShowing && !alive
