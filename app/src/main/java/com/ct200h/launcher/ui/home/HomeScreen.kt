package com.ct200h.launcher.ui.home

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import com.ct200h.launcher.ui.theme.Palette
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import com.ct200h.launcher.data.Place
import com.ct200h.launcher.media.NowPlaying
import com.ct200h.launcher.status.Fix
import com.ct200h.launcher.ui.theme.u

private var fadedInOnce = false

@Composable
fun HomeScreen(
    date: String,
    temp: String?,
    time: String,
    fix: Fix?,
    online: Boolean,
    now: NowPlaying?,
    art: Bitmap?,
    musicLabel: String,
    home: Place,
    work: Place,
    mapExpanded: Boolean,
    onExpandMap: () -> Unit,
    onCollapseMap: () -> Unit,
    onOpenNav: () -> Unit,
    onOpenMusic: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onGo: (Place) -> Unit,
    homeTime: String? = null,
    workTime: String? = null,
    externalMap: Boolean = false,
) {
    val opacity = remember { Animatable(if (fadedInOnce) 1f else 0f) }
    LaunchedEffect(Unit) {
        opacity.animateTo(1f, tween(200))
        fadedInOnce = true
    }
    Column(
        modifier = Modifier.fillMaxSize().alpha(opacity.value),
        verticalArrangement = Arrangement.spacedBy(u(1.7f)),
    ) {
        TopLine(date, temp, time)
        // The side column slides away as the map expands, and back as it closes.
        val side by animateFloatAsState(if (mapExpanded) 0f else 1f, tween(200), label = "side")
        Row(Modifier.fillMaxSize()) {
            // where Google Maps is shown in this place, this screen draws no map of its own: only the
            // empty card it sits in, so there is never a second map to be seen behind it
            if (externalMap) Box(
                Modifier.weight(1.62f).fillMaxHeight().clip(RoundedCornerShape(u(2f))).background(Palette.Card)
                    .plainClick("Open map", feedback = false, onClick = onOpenNav),
            ) else MapCard(
                fix, online, mapExpanded, onExpandMap, onCollapseMap, onOpenNav,
                Modifier.weight(1.62f).fillMaxHeight(),
            )
            if (side > 0.01f) Column(
                Modifier.weight(side).fillMaxHeight().padding(start = u(1.6f) * side).alpha(side)
                    .clipToBounds(),
                verticalArrangement = Arrangement.spacedBy(u(1.6f)),
            ) {
                NowPlayingCard(
                    now, art, musicLabel, onPlayPause, onNext, onPrev, onOpenMusic,
                    Modifier.weight(1.3f).fillMaxWidth(),
                )
                PlacesCard(home, work, onGo, Modifier.weight(1f).fillMaxWidth(), homeTime, workTime)
            }
        }
    }
}
