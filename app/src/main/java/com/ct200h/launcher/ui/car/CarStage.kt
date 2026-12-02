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

    /** Set just before the Car screen opens behind a held picture: the car then waits for [Car3d.go] before it arrives. */
    @Volatile var holdNext = false

    /** The car, building it now if it has not been built. Null if this screen cannot draw it. */
    fun car(context: Context, files: Car3d.Files? = null): Car3d? {
        if (failed) return null
        car?.let { return it }
        val made = Car3d(context.applicationContext)
        return try {
            made.start(files); car = made; made
        } catch (problem: Throwable) {
            runCatching { made.stop() }
            failed = true
            null
        }
    }

    /** The car if it has been built, without building it. */
    fun peek(): Car3d? = car

    /**
     * Builds the car ahead of time. Its files are read on a background thread first, so the screen
     * stays live for all but the short step that needs the graphics chip. Safe to call more than once.
     */
    suspend fun prepare(context: Context) {
        if (failed || car != null) return
        val files = runCatching { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Car3d.load(context) } }.getOrNull()
        car(context, files)
    }
}
