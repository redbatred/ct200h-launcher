package com.ct200h.launcher.ui.car

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.ct200h.launcher.car.Drive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** How much of the way round a finger dragged right across the car takes it. */
private const val SWEEP_PER_WIDTH = 0.7f

/**
 * The picture to show for a position [sweep] along the arc round the car: 0 is the main
 * angle and 1 is as far round as the pictures go. There are [frames] pictures in the arc.
 */
internal fun frameFor(sweep: Float, frames: Int): Int =
    if (frames <= 1) 0 else (sweep.coerceIn(0f, 1f) * (frames - 1)).roundToInt()

/** Dragging left carries the view round the car, dragging right brings it back. It stops at both ends. */
internal fun sweepAfterDrag(sweep: Float, dragPx: Float, widthPx: Float): Float =
    if (widthPx <= 0f) sweep else (sweep - dragPx / widthPx * SWEEP_PER_WIDTH).coerceIn(0f, 1f)

internal fun folderFor(drive: Drive): String = when (drive) {
    Drive.ELECTRIC -> "electric"
    Drive.ENGINE -> "engine"
    Drive.REGEN -> "regen"
    Drive.CHARGING -> "charging"
    Drive.READY, Drive.UNKNOWN -> "ready"
}

/**
 * The pictures of the car from all round, read from the app's assets as they are needed and
 * kept in a small memory cache so dragging stays smooth without holding every picture.
 */
class TurntableFrames(context: Context) {
    private val assets = context.applicationContext.assets
    private val cache = LruCache<String, ImageBitmap>(48)

    /** How many pictures make up the arc. Zero if the turntable was not packaged. */
    val count: Int = runCatching { assets.list("car/ready")?.size ?: 0 }.getOrDefault(0)

    fun cached(drive: Drive, frame: Int): ImageBitmap? = cache.get(key(drive, frame))

    suspend fun load(drive: Drive, frame: Int): ImageBitmap? {
        val key = key(drive, frame)
        cache.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val options = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
                assets.open(key).use { BitmapFactory.decodeStream(it, null, options) }?.asImageBitmap()
            }.getOrNull()?.also { cache.put(key, it) }
        }
    }

    private fun key(drive: Drive, frame: Int) = "car/${folderFor(drive)}/%03d.webp".format(frame)
}
