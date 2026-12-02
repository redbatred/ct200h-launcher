package com.ct200h.launcher.launch

/**
 * Whether to open the home screen again by itself. Only when it was the thing on screen when its
 * process ended, and has not already come back: an app the driver has in front is never interrupted.
 */
internal fun shouldRevive(wasShowing: Boolean, alive: Boolean): Boolean = wasShowing && !alive

/**
 * How long to wait before reopening the framed map when it is found missing (closed by Android, or
 * crashed). Quick at first; after a few tries in a row that did not hold, only now and then, so a map
 * that cannot start is not hammered.
 */
internal fun mapRetryMs(triesInARow: Int): Long = if (triesInARow < 3) 2_000L else 30_000L
