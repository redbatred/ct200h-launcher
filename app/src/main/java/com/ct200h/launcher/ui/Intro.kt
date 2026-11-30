package com.ct200h.launcher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import com.ct200h.launcher.ui.theme.Palette
import com.ct200h.launcher.ui.theme.textStyle
import com.ct200h.launcher.ui.theme.u
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Plays once when the screen starts with the car: a blue line draws out from the centre,
 * the model name rises onto it, then everything clears to reveal the home screen, which
 * has been loading underneath. A tap skips it.
 */
@Composable
fun Intro(onDone: () -> Unit) {
    val line = remember { Animatable(0f) }
    val name = remember { Animatable(0f) }
    val cover = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        delay(150)
        line.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
        name.animateTo(1f, tween(600, easing = FastOutSlowInEasing))
        delay(700)
        cover.animateTo(0f, tween(450))
        onDone()
    }

    Box(
        Modifier.fillMaxSize()
            .alpha(cover.value)
            .background(Palette.Background)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                scope.launch { cover.animateTo(0f, tween(200)); onDone() }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BasicText(
                "CT 200h",
                modifier = Modifier.alpha(name.value).offset(y = u(1.2f) * (1f - name.value)),
                style = textStyle(5.2f, Palette.TextPrimary, FontWeight.Medium).copy(letterSpacing = 0.18.em),
            )
            Spacer(Modifier.height(u(2f)))
            Box(Modifier.width(u(26f) * line.value).height(u(0.14f)).background(Palette.Accent))
        }
    }
}
