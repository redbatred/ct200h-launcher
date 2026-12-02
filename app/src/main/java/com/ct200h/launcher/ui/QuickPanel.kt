package com.ct200h.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.ct200h.launcher.ui.home.plainClick
import com.ct200h.launcher.ui.theme.Label
import com.ct200h.launcher.ui.theme.Palette
import com.ct200h.launcher.ui.theme.u

private const val PER_ROW = 4

/** One shortcut in the panel. */
class Shortcut(val name: String, val keepOpen: Boolean = false, val onOpen: () -> Unit)

/**
 * The panel that drops from the top: screen brightness, volume, and the unit's own
 * connection settings one tap away. It takes the place of Android's pull-down.
 */
@Composable
fun QuickPanel(
    brightness: Float, onBrightness: (Float) -> Unit,
    volume: Float, onVolume: (Float) -> Unit,
    shortcuts: List<Shortcut>, onClose: () -> Unit,
    recent: List<Shortcut> = emptyList(), notes: List<Shortcut> = emptyList(),
) {
    Box(Modifier.fillMaxSize().background(Color(0x99000000)).plainClick("Close panel", feedback = false, onClick = onClose)) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = u(9f)).padding(top = u(1.6f))
                .clip(RoundedCornerShape(u(2f))).background(Palette.Card)
                .plainClick("Panel", feedback = false) {}
                .padding(u(2.4f)),
            verticalArrangement = Arrangement.spacedBy(u(2.2f)),
        ) {
            if (notes.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(u(0.8f))) {
                Label("Notifications", 1.4f, Palette.TextSecondary)
                notes.take(4).forEach { n ->
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(u(1.2f))).background(Palette.RailActive)
                            .plainClick(n.name) { n.onOpen(); onClose() }.padding(horizontal = u(1.6f), vertical = u(1.2f)),
                    ) { Label(n.name, 1.5f, Palette.TextPrimary, maxLines = 1) }
                }
            }
            if (recent.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(u(0.8f))) {
                Label("Recent apps", 1.4f, Palette.TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(u(1.2f))) {
                    recent.forEach { r ->
                        Box(
                            Modifier.weight(1f).height(u(5.2f)).clip(RoundedCornerShape(u(1.4f))).background(Palette.RailActive)
                                .plainClick("Open " + r.name) { r.onOpen(); onClose() },
                            contentAlignment = Alignment.Center,
                        ) { Label(r.name, 1.5f, Palette.TextPrimary, FontWeight.Medium, maxLines = 1) }
                    }
                }
            }
            Slider("Brightness", brightness, onBrightness)
            Slider("Volume", volume, onVolume)
            // four to a row, every button the same width, so each keeps its place
            Column(verticalArrangement = Arrangement.spacedBy(u(1.2f))) {
                shortcuts.chunked(PER_ROW).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(u(1.2f))) {
                        row.forEach { s ->
                            Box(
                                Modifier.weight(1f).height(u(5.6f)).clip(RoundedCornerShape(u(1.4f))).background(Palette.RailActive)
                                    .plainClick(s.name) { s.onOpen(); if (!s.keepOpen) onClose() },
                                contentAlignment = Alignment.Center,
                            ) { Label(s.name, 1.5f, Palette.TextPrimary, FontWeight.Medium, maxLines = 1) }
                        }
                        repeat(PER_ROW - row.size) { Box(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

/** A wide level that follows a finger dragged along it, or jumps to a tap. */
@Composable
private fun Slider(name: String, value: Float, onChange: (Float) -> Unit) {
    var width by remember { mutableStateOf(1f) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Label(name, 1.5f, Palette.TextSecondary, modifier = Modifier.padding(end = u(2f)).fillMaxWidth(0.14f))
        Box(
            Modifier.weight(1f).height(u(4.6f)).onSizeChanged { width = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(onDragStart = { onChange((it.x / width).coerceIn(0f, 1f)) }) { change, _ ->
                        onChange((change.position.x / width).coerceIn(0f, 1f))
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(Modifier.fillMaxWidth().height(u(1.0f)).clip(CircleShape).background(Palette.Track)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(value.coerceIn(0f, 1f)).clip(CircleShape).background(Palette.TextPrimary))
            }
        }
    }
}
