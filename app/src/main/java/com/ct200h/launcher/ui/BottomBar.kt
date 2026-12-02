package com.ct200h.launcher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import com.ct200h.launcher.media.NowPlaying
import com.ct200h.launcher.status.overLimit
import com.ct200h.launcher.status.speedText
import com.ct200h.launcher.ui.home.plainClick
import com.ct200h.launcher.ui.theme.Label
import com.ct200h.launcher.ui.theme.Palette
import com.ct200h.launcher.ui.theme.u

/** What the bar can ask for. */
class BarActions(
    val onPrev: () -> Unit, val onPlayPause: () -> Unit, val onNext: () -> Unit,
    val onQuieter: () -> Unit, val onLouder: () -> Unit,
    val onOpenMusic: () -> Unit, val onOpenCar: () -> Unit,
    val onMute: () -> Unit = {},
)

/**
 * The strip along the bottom of every screen: what is playing with its controls on the left,
 * road speed and the posted limit in the middle, volume on the right. Always in the same place.
 */
@Composable
fun BottomBar(now: NowPlaying?, speedKmh: Double?, limit: Int?, volume: Float, actions: BarActions, muted: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().height(u(5.4f)).clip(RoundedCornerShape(u(1.6f))).background(Palette.Card)
            .padding(horizontal = u(1.2f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Glyph(AppIcons.Prev, "Previous track", actions.onPrev)
            Glyph(if (now?.playing == true) AppIcons.Pause else AppIcons.Play, if (now?.playing == true) "Pause music" else "Play music", if (now == null) actions.onOpenMusic else actions.onPlayPause)
            Glyph(AppIcons.Next, "Next track", actions.onNext)
            Spacer(Modifier.width(u(1f)))
            // the track opens the music app, the speed opens the car
            Column(Modifier.weight(1f).plainClick("Open music app", onClick = actions.onOpenMusic)) {
                Label(now?.title ?: "Nothing playing", 1.5f, if (now == null) Palette.TextSecondary else Palette.TextPrimary, FontWeight.Medium, maxLines = 1)
                if (now != null && now.artist.isNotBlank()) Label(now.artist, 1.25f, Palette.TextSecondary, maxLines = 1)
            }
        }
        Row(Modifier.plainClick("Open car screen", onClick = actions.onOpenCar), verticalAlignment = Alignment.CenterVertically) {
            Label(speedText(speedKmh), 2.6f, if (overLimit(speedKmh, limit)) Palette.Accent else Palette.TextPrimary, FontWeight.SemiBold)
            Spacer(Modifier.width(u(0.6f)))
            Label("km/h", 1.25f, Palette.TextSecondary)
            if (limit != null) {
                Spacer(Modifier.width(u(1.6f)))
                // the limit as a plain roundel, like the sign at the roadside
                Box(Modifier.size(u(3.6f)).clip(CircleShape).background(Palette.TextPrimary), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(u(3.0f)).clip(CircleShape).background(Palette.Card), contentAlignment = Alignment.Center) {
                        Label(limit.toString(), 1.45f, Palette.TextPrimary, FontWeight.SemiBold)
                    }
                }
            }
        }
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.weight(1f))
            Sign("−", "Volume down", actions.onQuieter)
            // a touch on the level itself silences the music and brings it back at the same level
            Box(Modifier.width(u(11f)).height(u(4.6f)).plainClick(if (muted) "Sound on" else "Mute", actions.onMute), contentAlignment = Alignment.Center) {
                Box(Modifier.fillMaxWidth().height(u(0.5f)).clip(CircleShape).background(Palette.Track)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(volume.coerceIn(0f, 1f)).clip(CircleShape).background(if (muted) Palette.TextSoft else Palette.TextPrimary))
                }
            }
            Sign("+", "Volume up", actions.onLouder)
        }
    }
}

@Composable
private fun Glyph(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(Modifier.size(u(4.6f)).plainClick(label, onClick), contentAlignment = Alignment.Center) {
        Image(icon, contentDescription = null, modifier = Modifier.size(u(2f)), colorFilter = ColorFilter.tint(Palette.TextPrimary))
    }
}

@Composable
private fun Sign(text: String, label: String, onClick: () -> Unit) {
    Box(Modifier.size(u(4.6f)).plainClick(label, onClick), contentAlignment = Alignment.Center) {
        Label(text, 2.6f, Palette.TextPrimary)
    }
}
