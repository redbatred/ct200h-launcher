package com.ct200h.launcher.ui.settings

import android.graphics.drawable.Drawable
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import com.ct200h.launcher.apps.AppEntry
import com.ct200h.launcher.launch.Slot
import com.ct200h.launcher.ui.AppIcon
import com.ct200h.launcher.ui.home.plainClick
import com.ct200h.launcher.ui.theme.Label
import com.ct200h.launcher.ui.theme.Palette
import com.ct200h.launcher.ui.theme.u

fun pickerTitle(slot: Slot): String = when (slot) {
    Slot.MUSIC -> "Choose your music app"
    Slot.PHONE -> "Choose your phone app"
    Slot.CAMERA -> "Choose your camera app"
    Slot.NAV -> "Choose your navigation app"
}

/** A list of every app on the unit to choose one from. Covers the content area; the rail stays. */
@Composable
fun AppPicker(
    title: String,
    apps: List<AppEntry>,
    iconFor: (String) -> Drawable?,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    Column(
        Modifier.fillMaxSize()
            .background(Palette.Background)
            .clip(RoundedCornerShape(u(2f)))
            .background(Palette.Card)
            .plainClick("Picker", {})
            .padding(horizontal = u(2.4f), vertical = u(2f)),
    ) {
        Row(Modifier.fillMaxWidth().padding(bottom = u(1.2f)), verticalAlignment = Alignment.CenterVertically) {
            Label(title, 2f, Palette.TextPrimary, FontWeight.Medium, modifier = Modifier.weight(1f))
            Label(
                "Cancel", 1.7f, Palette.TextSecondary,
                modifier = Modifier.plainClick("Cancel", onDismiss).padding(horizontal = u(1f), vertical = u(1.6f)),
            )
        }
        if (apps.isEmpty()) {
            Label("No apps to show", 1.7f, Palette.TextSecondary)
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(apps, key = { it.pkg }) { app ->
                Row(
                    Modifier.fillMaxWidth().height(u(6f)).plainClick(app.label) { onPick(app.pkg) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(u(1.6f)),
                ) {
                    AppIcon(app.pkg, iconFor, u(3.6f))
                    Label(app.label, 1.7f, Palette.TextPrimary)
                }
            }
        }
    }
}
