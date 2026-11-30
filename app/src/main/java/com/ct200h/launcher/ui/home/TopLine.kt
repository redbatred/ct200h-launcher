package com.ct200h.launcher.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.ct200h.launcher.ui.theme.Label
import com.ct200h.launcher.ui.theme.Palette
import com.ct200h.launcher.ui.theme.u

/** What the car most needs the driver to know right now, if anything. Shown beside the date on every screen. */
val LocalNotice = androidx.compose.runtime.compositionLocalOf<String?> { null }

@Composable
fun TopLine(date: String, temp: String?, time: String) {
    Row(Modifier.fillMaxWidth()) {
        Label(date, 1.55f, Palette.TextSecondary, modifier = Modifier.alignByBaseline())
        LocalNotice.current?.let {
            Spacer(Modifier.width(u(2.4f)))
            Label(it, 1.55f, Palette.TextPrimary, FontWeight.Medium, modifier = Modifier.alignByBaseline())
        }
        Spacer(Modifier.weight(1f))
        Row(Modifier.alignByBaseline(), horizontalArrangement = Arrangement.spacedBy(u(2f))) {
            if (temp != null) {
                Label(temp, 1.55f, Palette.TextSecondary, modifier = Modifier.alignByBaseline())
            }
            Label(time, 2f, Palette.TextPrimary, FontWeight.Medium, modifier = Modifier.alignByBaseline())
        }
    }
}
