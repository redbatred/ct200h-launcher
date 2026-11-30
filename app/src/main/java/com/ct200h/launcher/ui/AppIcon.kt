package com.ct200h.launcher.ui

import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.core.graphics.drawable.toBitmap
import com.ct200h.launcher.ui.theme.Palette

/** Drawn icons are kept so screens open instantly after the first time. */
private val iconCache = java.util.concurrent.ConcurrentHashMap<String, ImageBitmap>()

/**
 * Prepares every app's icon ahead of time, off the main thread, so the Apps screen and the
 * choosers open with all their icons already there instead of drawing them one by one.
 */
suspend fun warmIcons(packages: List<String>, iconFor: (String) -> Drawable?) = withContext(Dispatchers.Default) {
    for (pkg in packages) if (!iconCache.containsKey(pkg)) {
        try { iconFor(pkg)?.toBitmap(192, 192)?.asImageBitmap()?.also { it.prepareToDraw(); iconCache[pkg] = it } } catch (e: Exception) { }
    }
}

/** An app's own icon, clipped to the launcher's rounded square. */
@Composable
fun AppIcon(pkg: String, iconFor: (String) -> Drawable?, size: Dp, modifier: Modifier = Modifier) {
    val bitmap by produceState(iconCache[pkg], pkg) {
        if (value == null) {
            value = withContext(Dispatchers.Default) {
                try { iconFor(pkg)?.toBitmap(192, 192)?.asImageBitmap() } catch (e: Exception) { null }
            }?.also { iconCache[pkg] = it }
        }
    }
    val shaped = modifier.size(size).clip(RoundedCornerShape(size * 0.23f))
    if (bitmap != null) {
        Image(bitmap!!, contentDescription = null, modifier = shaped)
    } else {
        Box(shaped.background(Palette.RailActive))
    }
}
