package com.ct200h.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.ct200h.launcher.ui.theme.Palette
import com.ct200h.launcher.ui.theme.u

/** The fixed rail, the content area beside it, and the bar along the bottom. */
@Composable
fun Shell(current: Screen, lit: RailItem?, onRail: (RailItem) -> Unit, bar: @Composable () -> Unit, content: @Composable () -> Unit) {
    Row(Modifier.fillMaxSize().background(Palette.Background)) {
        Rail(current, lit, onRail)
        Column(
            Modifier.fillMaxSize().padding(start = u(0.4f), top = u(2.3f), end = u(2.6f), bottom = u(1.6f)),
            verticalArrangement = Arrangement.spacedBy(u(1.4f)),
        ) {
            Box(Modifier.weight(1f).fillMaxWidth()) { content() }
            bar()
        }
    }
}
