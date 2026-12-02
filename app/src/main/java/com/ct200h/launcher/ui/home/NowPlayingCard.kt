package com.ct200h.launcher.ui.home

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.getValue
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.ct200h.launcher.media.NowPlaying
import com.ct200h.launcher.ui.AppIcons
import com.ct200h.launcher.ui.theme.Label
import com.ct200h.launcher.ui.theme.Palette
import com.ct200h.launcher.ui.theme.u

@Composable
fun NowPlayingCard(
    now: NowPlaying?,
    art: Bitmap?,
    idleLabel: String,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(u(2f)))
            .background(Palette.Card)
            .padding(u(2f)),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().plainClick("Open music", onOpen),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(u(1.5f)),
        ) {
            Artwork(art)
            Column(verticalArrangement = Arrangement.spacedBy(u(0.4f))) {
                Label(now?.title ?: idleLabel, 1.9f, Palette.TextPrimary, FontWeight.SemiBold)
                Label(if (now == null) "Nothing playing" else now.artist, 1.5f, Palette.TextSecondary)
            }
        }
        Box(
            Modifier.fillMaxWidth().height(u(0.3f)).clip(CircleShape).background(Palette.Track)
        ) {
            Box(
                Modifier.fillMaxHeight().fillMaxWidth(now?.progress ?: 0f)
                    .clip(CircleShape).background(Palette.TextPrimary)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (now == null) {
                PlayCircle(AppIcons.Play, "Open music", onOpen)
            } else {
                Control(AppIcons.Prev, "Previous", onPrev)
                Box(Modifier.padding(horizontal = u(2.7f))) {
                    PlayCircle(
                        if (now.playing) AppIcons.Pause else AppIcons.Play,
                        if (now.playing) "Pause" else "Play",
                        onPlayPause,
                    )
                }
                Control(AppIcons.Next, "Next", onNext)
            }
        }
    }
}

@Composable
private fun Artwork(art: Bitmap?) {
    val shape = Modifier.size(u(8f)).clip(RoundedCornerShape(u(1f)))
    if (art != null) {
        Image(art.asImageBitmap(), contentDescription = null, modifier = shape, contentScale = ContentScale.Crop)
    } else {
        Box(shape.background(Palette.RailActive), contentAlignment = Alignment.Center) {
            Image(
                AppIcons.Music, contentDescription = null, modifier = Modifier.size(u(3f)),
                colorFilter = ColorFilter.tint(Palette.RailIdle),
            )
        }
    }
}

/** A transport control with a 5u touch area around a 2.4u glyph. */
@Composable
private fun Control(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(Modifier.size(u(5f)).plainClick(label, onClick), contentAlignment = Alignment.Center) {
        Image(
            icon, contentDescription = null, modifier = Modifier.size(u(2.4f)),
            colorFilter = ColorFilter.tint(Palette.TextPrimary),
        )
    }
}

@Composable
private fun PlayCircle(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(u(5f)).clip(CircleShape).background(Palette.TextPrimary).plainClick(label, onClick),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            icon, contentDescription = null, modifier = Modifier.size(u(2.4f)),
            colorFilter = ColorFilter.tint(Color.Black),
        )
    }
}

/**
 * A tap target with no ripple. While a finger is on it, it dims and eases in a touch, so every
 * button answers at once. Large surfaces pass [feedback] false.
 */
@Composable
internal fun Modifier.plainClick(label: String, onClick: () -> Unit): Modifier = plainClick(label, true, onClick)

@Composable
internal fun Modifier.plainClick(label: String, feedback: Boolean, onClick: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val down by androidx.compose.animation.core.animateFloatAsState(
        if (pressed && feedback) 1f else 0f, androidx.compose.animation.core.tween(if (pressed) 60 else 180), label = "press",
    )
    return this
        .graphicsLayer { alpha = 1f - 0.35f * down; scaleX = 1f - 0.03f * down; scaleY = 1f - 0.03f * down }
        // buttons that show a press also answer with a soft click; silent areas (a backdrop, the car) stay silent
        .clickable(interactionSource = interaction, indication = null, onClick = { if (feedback) com.ct200h.launcher.ui.TouchSound.play(); onClick() })
        .semantics { contentDescription = label }
}
