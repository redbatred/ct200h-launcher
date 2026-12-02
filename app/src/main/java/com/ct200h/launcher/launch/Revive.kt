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

/**
 * Whether the framed map belongs on screen: Home is showing, nothing of the home screen's own lies over
 * it, the driver has not just opened another app, and there is a map app to show.
 */
internal fun mapWanted(onHome: Boolean, covered: Boolean, away: Boolean, ready: Boolean, installed: Boolean): Boolean =
    onHome && !covered && !away && ready && installed
