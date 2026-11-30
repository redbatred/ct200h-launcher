package com.ct200h.launcher.ui.home

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
    onOpenNav: () -> Unit,
    onOpenMusic: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onGo: (Place) -> Unit,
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
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(u(1.6f))) {
            MapCard(fix, online, onOpenNav, Modifier.weight(1.62f).fillMaxHeight())
            Column(
                Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(u(1.6f)),
            ) {
                NowPlayingCard(
                    now, art, musicLabel, onPlayPause, onNext, onPrev, onOpenMusic,
                    Modifier.weight(1.3f).fillMaxWidth(),
                )
                PlacesCard(home, work, onGo, Modifier.weight(1f).fillMaxWidth())
            }
        }
    }
}
