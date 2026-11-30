package com.ct200h.launcher.ui.car

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import com.ct200h.launcher.car.Drive
import com.ct200h.launcher.ui.theme.Palette

private const val BODY =
    "M6 28.6L6 23Q6.3 19 9 17L20 9Q23 7 30 6.6L52 6.2Q60 6.5 66 10.5L75 16Q88 17.5 93 20.5" +
        "Q95.5 22 95.5 25L95.5 28.5Q95.5 29.5 94 29.5L83.5 29.5A7.5 7.5 0 0 0 68.5 29.5" +
        "L29.5 29.5A7.5 7.5 0 0 0 14.5 29.5L6.8 29.5Q6 29.5 6 28.6Z"
private const val GLASS =
    "M24 10.6L31 8.7L51 8.3Q58 8.5 63 11.6L69 15.4L21.5 15.4Q21.4 12.6 24 10.6ZM46 8.4L46 15.4"

/**
 * The car from the side, front to the right, with its two power sources drawn inside:
 * the hybrid battery at the back and the engine at the front. The lines to the driven
 * front wheel light up to show where power is going. Nothing here moves.
 */
@Composable
fun CarDrawing(drive: Drive, batteryPct: Double?, modifier: Modifier = Modifier) {
    val body = remember { PathParser().parsePathString(BODY).toPath() }
    val glass = remember { PathParser().parsePathString(GLASS).toPath() }
    val outline = Palette.RailIdle
    val dim = Palette.Track
    val electric = Palette.Accent
    val engine = Palette.TextPrimary

    val engineOn = drive == Drive.ENGINE || drive == Drive.CHARGING
    val batteryLine = drive == Drive.ELECTRIC || drive == Drive.REGEN || drive == Drive.CHARGING
    val engineLine = drive == Drive.ENGINE || drive == Drive.CHARGING

    Canvas(modifier.aspectRatio(100f / 38f)) {
        val k = size.width / 100f
        scale(k, k, pivot = Offset.Zero) {
            val thin = Stroke(width = 0.45f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val flow = Stroke(width = 0.7f, cap = StrokeCap.Round, join = StrokeJoin.Round)

            drawPath(glass, dim, style = thin)
            drawPath(body, outline, style = thin)
            for (x in listOf(22f, 76f)) {
                drawCircle(outline, radius = 6.1f, center = Offset(x, 30f), style = thin)
                drawCircle(dim, radius = 2.6f, center = Offset(x, 30f), style = thin)
            }

            // battery to front wheel, along the floor
            val batteryColor = if (batteryLine) electric else dim
            drawLine(batteryColor, Offset(31f, 23f), Offset(63f, 23f), flow.width, StrokeCap.Round)
            drawLine(batteryColor, Offset(63f, 23f), Offset(69.5f, 26.5f), flow.width, StrokeCap.Round)
            // engine to front wheel
            drawLine(
                if (engineLine) engine else dim, Offset(84f, 25.5f), Offset(81.5f, 27f), flow.width, StrokeCap.Round,
            )

            // hybrid battery, filled to its charge
            val batteryTopLeft = Offset(13f, 20.4f)
            val batterySize = Size(17f, 5.2f)
            val level = ((batteryPct ?: 0.0) / 100.0).coerceIn(0.0, 1.0).toFloat()
            if (level > 0f) {
                drawRoundRect(
                    electric.copy(alpha = if (batteryLine) 1f else 0.55f),
                    Offset(batteryTopLeft.x + 0.7f, batteryTopLeft.y + 0.7f),
                    Size((batterySize.width - 1.4f) * level, batterySize.height - 1.4f),
                    CornerRadius(0.5f),
                )
            }
            drawRoundRect(
                if (batteryPct != null) electric else outline, batteryTopLeft, batterySize, CornerRadius(1f), style = thin,
            )

            // engine
            val engineTopLeft = Offset(82.5f, 20.6f)
            val engineSize = Size(9f, 4.6f)
            if (engineOn) drawRoundRect(engine, engineTopLeft, engineSize, CornerRadius(1f))
            else drawRoundRect(outline, engineTopLeft, engineSize, CornerRadius(1f), style = thin)
        }
    }
}
