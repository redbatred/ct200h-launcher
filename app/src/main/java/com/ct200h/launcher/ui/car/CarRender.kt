package com.ct200h.launcher.ui.car

import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.ct200h.launcher.R
import com.ct200h.launcher.car.Drive
import kotlin.math.sin

private const val PICTURE_RATIO = 1800f / 1016f

/** The picture of the car for each way it can be driving. */
@DrawableRes
internal fun renderFor(drive: Drive): Int = when (drive) {
    Drive.ELECTRIC -> R.drawable.car_electric
    Drive.ENGINE -> R.drawable.car_engine
    Drive.REGEN -> R.drawable.car_regen
    Drive.CHARGING -> R.drawable.car_charging
    Drive.READY, Drive.UNKNOWN -> R.drawable.car_ready
}

private fun Tint.color(): Color = when (this) {
    Tint.ELECTRIC -> Color(0xFF6FA8FF)
    Tint.RECOVERY -> Color(0xFF5BE3B8)
    Tint.ENGINE -> Color(0xFFFFFFFF)
}

/**
 * The car as a see-through render on black. The engine, motor and hybrid battery are lit
 * according to where power is going, the lit parts breathe slowly, and light runs along
 * the cable and shafts in the direction the energy is moving.
 */
@Composable
fun CarRender(drive: Drive, modifier: Modifier = Modifier) {
    val clock = rememberInfiniteTransition(label = "car")
    val travel by clock.animateFloat(
        0f, 1f, infiniteRepeatable(tween(1500, easing = LinearEasing)), label = "travel",
    )
    val breath by clock.animateFloat(
        0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart), label = "breath",
    )
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(Modifier.aspectRatio(PICTURE_RATIO)) {
            Image(painterResource(R.drawable.car_ready), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            Crossfade(drive, Modifier.fillMaxSize(), animationSpec = tween(600), label = "mode") { shown ->
                if (renderFor(shown) != R.drawable.car_ready) {
                    val glow = 0.82f + 0.18f * sin(breath * 2f * Math.PI.toFloat())
                    Image(
                        painterResource(renderFor(shown)), null, Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit, alpha = glow,
                    )
                }
                val flows = flowsFor(shown)
                if (flows.isNotEmpty()) Canvas(Modifier.fillMaxSize()) { flows.forEach { drawFlow(it, travel) } }
            }
        }
    }
}

/** Streaks of light moving along one path, spaced evenly, fading in and out at its ends. */
private fun DrawScope.drawFlow(flow: Flow, travel: Float) {
    val color = flow.tint.color()
    val length = pathLength(flow.path)
    val streaks = (length / 0.07f).toInt().coerceIn(1, 4)
    val white = flow.tint == Tint.ENGINE
    val head = size.width * (if (white) 0.0045f else 0.0065f)
    val strength = if (white) 0.32f else 0.55f
    for (i in 0 until streaks) {
        val t = (travel + i.toFloat() / streaks) % 1f
        val ends = (minOf(t, 1f - t) / 0.12f).coerceIn(0f, 1f)
        for (step in 0 until 14) {
            val at = t - step * 0.0045f / length.coerceAtLeast(0.01f)
            if (at < 0f) break
            val p = pointAlong(flow.path, at)
            val centre = Offset(p.x * size.width, p.y * size.height)
            val fade = ends * (1f - step / 14f)
            val radius = head * (1f - step / 22f)
            drawCircle(
                Brush.radialGradient(
                    listOf(color.copy(alpha = strength * fade), Color.Transparent), centre, radius * 2.6f,
                ),
                radius * 2.6f, centre, blendMode = BlendMode.Plus,
            )
            if (step < 5) drawCircle(Color.White.copy(alpha = (if (white) 0.6f else 0.9f) * fade), radius * 0.45f, centre, blendMode = BlendMode.Plus)
        }
    }
}
