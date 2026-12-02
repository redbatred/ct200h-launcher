package com.ct200h.launcher.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.ct200h.launcher.status.Network
import com.ct200h.launcher.status.passwordOk
import com.ct200h.launcher.ui.home.plainClick
import com.ct200h.launcher.ui.theme.Label
import com.ct200h.launcher.ui.theme.Palette
import com.ct200h.launcher.ui.theme.textStyle
import com.ct200h.launcher.ui.theme.u

/**
 * The launcher's own list of Wi-Fi networks. A saved or open network joins on a touch; one that needs
 * a password opens a field under its name.
 */
@Composable
fun WifiPicker(
    networks: List<Network>,
    wifiOn: Boolean,
    message: String?,
    onJoin: (name: String, password: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    var asking by remember { mutableStateOf<String?>(null) }
    var password by remember { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize()
            .background(Palette.Background)
            .clip(RoundedCornerShape(u(2f)))
            .background(Palette.Card)
            .plainClick("Networks", {})
            .padding(horizontal = u(2.4f), vertical = u(2f)),
    ) {
        Row(Modifier.fillMaxWidth().padding(bottom = u(1.2f)), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Label("Wi-Fi networks", 2f, Palette.TextPrimary, FontWeight.Medium)
                if (message != null) Label(message, 1.5f, Palette.TextSecondary)
            }
            Label(
                "Done", 1.7f, Palette.TextSecondary,
                modifier = Modifier.plainClick("Done", onDismiss).padding(horizontal = u(1f), vertical = u(1.6f)),
            )
        }
        if (networks.isEmpty()) {
            Label(if (wifiOn) "Looking for networks" else "Wi-Fi is off. Turn it on to see networks.", 1.7f, Palette.TextSecondary)
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(networks, key = { it.name }) { net ->
                Column {
                    Row(
                        Modifier.fillMaxWidth().height(u(6.4f)).plainClick(net.name) {
                            when {
                                net.connected -> Unit
                                net.saved || !net.secured -> { asking = null; onJoin(net.name, null) }
                                else -> { asking = if (asking == net.name) null else net.name; password = "" }
                            }
                        },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(u(1.8f)),
                    ) {
                        Bars(net.bars)
                        Column(Modifier.weight(1f)) {
                            Label(net.name, 1.7f, Palette.TextPrimary, if (net.connected) FontWeight.Medium else FontWeight.Normal)
                            Label(net.status(), 1.4f, Palette.TextSecondary)
                        }
                    }
                    if (asking == net.name) {
                        val focus = remember { FocusRequester() }
                        LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
                        val join = { if (passwordOk(password)) { onJoin(net.name, password); asking = null } }
                        Row(
                            Modifier.fillMaxWidth().padding(bottom = u(1.2f)),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(u(1.4f)),
                        ) {
                            Box(
                                Modifier.weight(1f).height(u(5f)).clip(RoundedCornerShape(u(1.5f)))
                                    .background(Palette.Background).padding(horizontal = u(1.8f)),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (password.isEmpty()) Label("Password", 1.6f, Palette.TextSecondary)
                                BasicTextField(
                                    value = password, onValueChange = { password = it }, singleLine = true,
                                    textStyle = textStyle(1.6f, Palette.TextPrimary),
                                    cursorBrush = SolidColor(Palette.TextPrimary),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = { join() }),
                                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                                )
                            }
                            Label(
                                "Join", 1.7f, if (passwordOk(password)) Palette.TextPrimary else Palette.TextSoft, FontWeight.Medium,
                                modifier = Modifier.plainClick("Join") { join() }.padding(horizontal = u(1.6f), vertical = u(1.4f)),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Four rising bars; the lit ones show the signal. */
@Composable
private fun Bars(lit: Int) {
    val on = Palette.TextPrimary
    val off = Palette.Track
    Canvas(Modifier.size(u(2.6f), u(2.2f))) {
        val gap = size.width * 0.1f
        val w = (size.width - gap * 3) / 4
        for (i in 0 until 4) {
            val h = size.height * (0.4f + 0.2f * i)
            drawRoundRect(
                if (i < lit) on else off,
                topLeft = Offset(i * (w + gap), size.height - h), size = Size(w, h), cornerRadius = CornerRadius(w / 2),
            )
        }
    }
}
