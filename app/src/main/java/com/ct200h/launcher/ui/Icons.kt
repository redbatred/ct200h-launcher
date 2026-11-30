package com.ct200h.launcher.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Thin line icons on a 24 grid. Tint is applied where they are drawn. */
object AppIcons {
    val Nav = stroked("M12 3l7 17-7-4-7 4z")
    val Music = stroked("M9 18V6l10-2v12", circle(6.5f, 18f, 2.5f), circle(16.5f, 16f, 2.5f))
    val Phone = stroked(
        "M6 3h3l2 5-2.5 1.5a11 11 0 0 0 6 6L16 13l5 2v3a2 2 0 0 1-2 2A16 16 0 0 1 4 5a2 2 0 0 1 2-2z"
    )
    val Camera = stroked(rect(3f, 7f, 13f, 10f, 2f), "M16 10.5l5-3v9l-5-3z")
    val Car = stroked(
        "M2.5 16v-2.5l2.2-4.6A1.6 1.6 0 0 1 6.1 8h8.3a1.6 1.6 0 0 1 1.3.7l2.4 3.3 2.5.6a1.2 1.2 0 0 1 .9 1.2V16h-1.5",
        "M8.9 16h5.7M4.7 16H2.5", circle(6.8f, 16f, 1.9f), circle(16.7f, 16f, 1.9f),
    )
    val Apps = stroked(
        rect(4f, 4f, 6f, 6f, 1.5f), rect(14f, 4f, 6f, 6f, 1.5f),
        rect(4f, 14f, 6f, 6f, 1.5f), rect(14f, 14f, 6f, 6f, 1.5f),
    )
    val Settings = stroked("M4 7h10M18 7h2M4 17h2M10 17h10", circle(16f, 7f, 2f), circle(8f, 17f, 2f))
    val Close = stroked("M6 6l12 12M18 6L6 18")
    val Search = stroked(circle(11f, 11f, 6f), "M16 16l4 4")
    val Home = stroked("M4 11l8-7 8 7v8a1 1 0 0 1-1 1h-4v-6H9v6H5a1 1 0 0 1-1-1z")
    val Work = stroked(rect(3f, 8f, 18f, 12f, 2f), "M9 8V6a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v2")
    val NavFilled = filled("M12 3l7 17-7-4-7 4z")
    val Play = filled("M8 5l11 7-11 7z")
    val Pause = filled(rect(7f, 5f, 3.4f, 14f, 1f), rect(13.6f, 5f, 3.4f, 14f, 1f))
    val Next = filled("M5 5l10 7-10 7z", rect(17f, 5f, 2.4f, 14f, 1f))
    val Prev = filled("M19 5L9 12l10 7z", rect(4.6f, 5f, 2.4f, 14f, 1f))

    private fun circle(cx: Float, cy: Float, r: Float) =
        "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0z"

    private fun rect(x: Float, y: Float, w: Float, h: Float, r: Float) =
        "M${x + r} ${y}h${w - 2 * r}a$r $r 0 0 1 $r ${r}v${h - 2 * r}a$r $r 0 0 1 ${-r} ${r}" +
            "h${-(w - 2 * r)}a$r $r 0 0 1 ${-r} ${-r}v${-(h - 2 * r)}a$r $r 0 0 1 $r ${-r}z"

    private fun builder() = ImageVector.Builder(
        defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f
    )

    private fun stroked(vararg paths: String): ImageVector {
        val b = builder()
        paths.forEach {
            b.addPath(
                pathData = PathParser().parsePathString(it).toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        return b.build()
    }

    private fun filled(vararg paths: String): ImageVector {
        val b = builder()
        paths.forEach {
            b.addPath(pathData = PathParser().parsePathString(it).toNodes(), fill = SolidColor(Color.Black))
        }
        return b.build()
    }
}
