package com.ct200h.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.ct200h.launcher.ui.home.plainClick
import com.ct200h.launcher.ui.theme.Label

/**
 * The screen put to rest for night driving: black, with only the time, drawn dim. Music and
 * navigation carry on underneath. A touch anywhere brings the screen back.
 */
@Composable
fun ScreenOff(time: String, onWake: () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color.Black).plainClick("Wake the screen", feedback = false, onClick = onWake),
        contentAlignment = Alignment.Center,
    ) { Label(time, 7f, Color(0xFF5A606A), FontWeight.Medium) }
}
