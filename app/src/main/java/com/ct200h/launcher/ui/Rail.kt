package com.ct200h.launcher.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.ct200h.launcher.ui.theme.Palette
import com.ct200h.launcher.ui.theme.u

enum class Screen { HOME, CAR, APPS, SETTINGS }

enum class RailItem(val label: String) {
    HOME("Home"), MUSIC("Music"), PHONE("Phone"), CAMERA("Camera"), CAR("Car"), APPS("Apps"), SETTINGS("Settings")
}

private fun RailItem.icon(): ImageVector = when (this) {
    RailItem.HOME -> AppIcons.Nav
    RailItem.MUSIC -> AppIcons.Music
    RailItem.PHONE -> AppIcons.Phone
    RailItem.CAMERA -> AppIcons.Camera
    RailItem.CAR -> AppIcons.Car
    RailItem.APPS -> AppIcons.Apps
    RailItem.SETTINGS -> AppIcons.Settings
}

private fun RailItem.isCurrent(screen: Screen) = when (this) {
    RailItem.HOME -> screen == Screen.HOME
    RailItem.CAR -> screen == Screen.CAR
    RailItem.APPS -> screen == Screen.APPS
    RailItem.SETTINGS -> screen == Screen.SETTINGS
    else -> false
}

@Composable
fun Rail(current: Screen, lit: RailItem?, onTap: (RailItem) -> Unit) {
    Column(
        modifier = Modifier.width(u(8.4f)).fillMaxHeight().padding(vertical = u(2.4f)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(u(1f)),
    ) {
        RailItem.entries.filter { it != RailItem.SETTINGS }.forEach { item ->
            RailButton(item, if (lit != null) item == lit else item.isCurrent(current)) { onTap(item) }
        }
        Spacer(Modifier.weight(1f))
        RailButton(RailItem.SETTINGS, lit == null && RailItem.SETTINGS.isCurrent(current)) { onTap(RailItem.SETTINGS) }
    }
}

@Composable
private fun RailButton(item: RailItem, active: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    // the highlight and the icon ease between states, so a selection is seen to move
    val back by animateColorAsState(if (active || pressed) Palette.RailActive else Color.Transparent, tween(160), label = "back")
    val tint by animateColorAsState(if (active) Color.White else Palette.RailIdle, tween(160), label = "tint")
    Box(
        modifier = Modifier
            .size(u(5.2f))
            .clip(RoundedCornerShape(u(1.5f)))
            .background(back)
            .clickable(interactionSource = interaction, indication = null, onClick = { TouchSound.play(); onClick() })
            .semantics { contentDescription = item.label },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            imageVector = item.icon(),
            contentDescription = null,
            modifier = Modifier.size(u(2.5f)),
            colorFilter = ColorFilter.tint(tint),
        )
    }
}
