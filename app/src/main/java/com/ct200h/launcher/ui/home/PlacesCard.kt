package com.ct200h.launcher.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import com.ct200h.launcher.data.Place
import com.ct200h.launcher.ui.AppIcons
import com.ct200h.launcher.ui.theme.Label
import com.ct200h.launcher.ui.theme.Palette
import com.ct200h.launcher.ui.theme.u

/** The line under a place name: the street part of its address, or a prompt to add one. */
fun placeSubtitle(address: String): String {
    val street = address.substringBefore(',').trim()
    return street.ifEmpty { "Add address" }
}

@Composable
fun PlacesCard(home: Place, work: Place, onGo: (Place) -> Unit, modifier: Modifier = Modifier, homeTime: String? = null, workTime: String? = null) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(u(2f)))
            .background(Palette.Card)
            .padding(horizontal = u(2f)),
        verticalArrangement = Arrangement.Center,
    ) {
        PlaceRow(AppIcons.Home, home, homeTime, Modifier.weight(1f)) { onGo(home) }
        Box(
            Modifier.fillMaxWidth().height(with(LocalDensity.current) { 1.toDp() })
                .background(Palette.Divider)
        )
        PlaceRow(AppIcons.Work, work, workTime, Modifier.weight(1f)) { onGo(work) }
    }
}

@Composable
private fun PlaceRow(icon: ImageVector, place: Place, time: String?, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier = modifier.fillMaxWidth().plainClick("Navigate to ${place.label}", onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(u(1.5f)),
    ) {
        Image(
            icon, contentDescription = null, modifier = Modifier.size(u(2.4f)),
            colorFilter = ColorFilter.tint(Palette.TextSoft),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(u(0.2f))) {
            Label(place.label, 1.7f, Palette.TextPrimary, FontWeight.Medium)
            Label(placeSubtitle(place.address), 1.4f, Palette.TextSecondary, maxLines = 1)
        }
        // how long the drive would take from here, when the owner has switched that on
        if (time != null) Label(time, 1.6f, Palette.TextSecondary, FontWeight.Medium)
    }
}
