package com.ct200h.launcher.ui.apps

import android.graphics.drawable.Drawable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import com.ct200h.launcher.apps.AppEntry
import com.ct200h.launcher.ui.AppIcon
import com.ct200h.launcher.ui.theme.Label
import com.ct200h.launcher.ui.theme.Palette
import com.ct200h.launcher.ui.theme.u

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppsScreen(
    apps: List<AppEntry>,
    iconFor: (String) -> Drawable?,
    onOpen: (String) -> Unit,
    onHide: (String) -> Unit,
) {
    if (apps.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Label("No apps to show", 1.7f, Palette.TextSecondary)
        }
        return
    }
    var menuFor by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    val shown = remember(apps, query) { com.ct200h.launcher.apps.searchApps(apps, query) }
    Column(Modifier.fillMaxSize()) {
    // a search box along the top; typing narrows the grid as you go
    Box(
        Modifier.fillMaxWidth().padding(start = u(1.2f), end = u(1.2f), bottom = u(1.2f)).height(u(5f))
            .clip(RoundedCornerShape(u(1.5f))).background(Palette.Card).padding(horizontal = u(1.8f)),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (query.isEmpty()) Label("Search apps", 1.6f, Palette.TextSecondary)
        androidx.compose.foundation.text.BasicTextField(
            value = query, onValueChange = { query = it }, singleLine = true,
            textStyle = com.ct200h.launcher.ui.theme.textStyle(1.6f, Palette.TextPrimary, FontWeight.Normal),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(Palette.TextPrimary),
            modifier = Modifier.fillMaxWidth(),
        )
    }
    if (shown.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Label("No app with that name", 1.7f, Palette.TextSecondary) }
    else LazyVerticalGrid(columns = GridCells.Fixed(6), modifier = Modifier.fillMaxSize()) {
        items(shown, key = { it.pkg }) { app ->
            Box(Modifier.fillMaxWidth().height(u(13f)), contentAlignment = Alignment.Center) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .combinedClickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { if (menuFor != null) menuFor = null else onOpen(app.pkg) },
                            onLongClick = { menuFor = app.pkg },
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    AppIcon(app.pkg, iconFor, u(6f))
                    Label(
                        app.label, 1.45f, Palette.TextSecondary,
                        modifier = Modifier.padding(top = u(1f), start = u(0.8f), end = u(0.8f)),
                    )
                }
                if (menuFor == app.pkg) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(u(1.5f)))
                            .background(Palette.RailActive)
                            .clickable { menuFor = null; onHide(app.pkg) }
                            .padding(horizontal = u(3f), vertical = u(1.7f)),
                    ) { Label("Hide", 1.7f, Palette.TextPrimary, FontWeight.Medium) }
                }
            }
        }
    }
}
}
