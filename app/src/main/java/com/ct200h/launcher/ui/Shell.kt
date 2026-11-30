package com.ct200h.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.ct200h.launcher.ui.theme.Palette
import com.ct200h.launcher.ui.theme.u

/** The fixed rail plus the content area beside it. */
@Composable
fun Shell(current: Screen, onRail: (RailItem) -> Unit, content: @Composable () -> Unit) {
    Row(Modifier.fillMaxSize().background(Palette.Background)) {
        Rail(current, onRail)
        Box(
            Modifier.fillMaxSize()
                .padding(start = u(0.4f), top = u(2.3f), end = u(2.6f), bottom = u(2.6f))
        ) { content() }
    }
}
