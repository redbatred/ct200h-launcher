package com.ct200h.launcher.ui.car

import android.content.Context

/**
 * Keeps the one 3D car for the whole app. It is built once, shortly after the home screen
 * appears, and then kept, so opening the Car screen never waits for it.
 *
 * Use only from the main thread: the 3D engine belongs to the thread that made it.
 */
object CarStage {
    private var car: Car3d? = null
    private var failed = false

    /** The car, building it now if it has not been built. Null if this screen cannot draw it. */
    fun car(context: Context): Car3d? {
        if (failed) return null
        car?.let { return it }
        val made = Car3d(context.applicationContext)
        return try {
            made.start(); car = made; made
        } catch (problem: Throwable) {
            runCatching { made.stop() }
            failed = true
            null
        }
    }

    /** The car if it has been built, without building it. */
    fun peek(): Car3d? = car

    /** Builds the car ahead of time. Safe to call more than once. */
    fun prepare(context: Context) { car(context) }
}
