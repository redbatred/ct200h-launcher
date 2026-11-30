package com.ct200h.launcher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import com.ct200h.launcher.ui.theme.Palette
import com.ct200h.launcher.ui.theme.textStyle
import com.ct200h.launcher.ui.theme.u
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Plays once when the screen starts with the car. On black, a soft edge of light travels
 * across and leaves the marque's name behind it; the name settles; a single glint crosses
 * it; the model name comes up beneath; then everything clears to the home screen, which
 * has been loading underneath. A tap skips it.
 */
@Composable
fun Intro(onDone: () -> Unit) {
    val reveal = remember { Animatable(0f) }   // how far the light has travelled across the name
    val settle = remember { Animatable(0f) }   // the name easing back to rest
    val glint = remember { Animatable(0f) }    // one highlight crossing the finished name
    val model = remember { Animatable(0f) }
    val cover = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val glide = remember { CubicBezierEasing(0.22f, 0.61f, 0.20f, 1f) }

    LaunchedEffect(Unit) {
        delay(350)
        launch { settle.animateTo(1f, tween(2600, easing = glide)) }
        reveal.animateTo(1f, tween(1500, easing = glide))
        launch { model.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
        delay(250)
        glint.animateTo(1f, tween(1100, easing = LinearEasing))
        delay(650)
        cover.animateTo(0f, tween(650))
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
                "LEXUS",
                modifier = Modifier
                    // the last letter's spacing would push the word off centre; balance it
                    .padding(start = u(4.2f))
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.Offscreen
                        val s = 1.045f - 0.045f * settle.value
                        scaleX = s; scaleY = s
                    }
                    .drawWithContent {
                        drawContent()
                        val w = size.width
                        val soft = w * 0.30f
                        // keep only what the light has passed, with a soft leading edge
                        val front = -soft + (w + soft * 2f) * reveal.value
                        drawRect(
                            Brush.horizontalGradient(
                                0f to Color.Black, 1f to Color.Transparent,
                                startX = front - soft, endX = front,
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                        // the light itself, riding the leading edge and fading as it finishes
                        val lead = (1f - reveal.value).coerceIn(0f, 1f)
                        if (lead > 0f) drawRect(
                            Brush.horizontalGradient(
                                0f to Color.Transparent, 0.75f to Color.White.copy(alpha = 0.9f * lead), 1f to Color.Transparent,
                                startX = front - soft * 1.1f, endX = front + soft * 0.05f,
                            ),
                            blendMode = BlendMode.SrcAtop,
                        )
                        // one glint across the finished name
                        if (glint.value > 0f && glint.value < 1f) {
                            val at = -w * 0.25f + w * 1.5f * glint.value
                            drawRect(
                                Brush.linearGradient(
                                    0f to Color.Transparent, 0.5f to Color.White, 1f to Color.Transparent,
                                    start = Offset(at - w * 0.10f, 0f), end = Offset(at + w * 0.10f, size.height),
                                ),
                                blendMode = BlendMode.SrcAtop,
                            )
                        }
                    },
                style = textStyle(8.4f, Color(0xFFC9CED6), FontWeight.Medium).copy(letterSpacing = 0.5.em),
            )
            Spacer(Modifier.height(u(2.6f)))
            BasicText(
                "CT 200h",
                modifier = Modifier.padding(start = u(0.7f)).alpha(model.value * 0.9f).graphicsLayer { translationY = (1f - model.value) * size.height * 0.35f },
                style = textStyle(2.1f, Palette.TextSecondary, FontWeight.Normal).copy(letterSpacing = 0.34.em),
            )
        }
    }
}
