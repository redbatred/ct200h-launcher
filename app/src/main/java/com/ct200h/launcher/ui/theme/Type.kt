package com.ct200h.launcher.ui.theme

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.ct200h.launcher.R

val Hanken = FontFamily(
    Font(R.font.hanken_grotesk_regular, FontWeight.Normal),
    Font(R.font.hanken_grotesk_medium, FontWeight.Medium),
    Font(R.font.hanken_grotesk_semibold, FontWeight.SemiBold),
)

@Composable
fun textStyle(size: Float, color: Color, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = Hanken, fontSize = usp(size), color = color, fontWeight = weight)

/** Single line label in layout units. Long text ends in an ellipsis. */
@Composable
fun Label(
    text: String,
    size: Float,
    color: Color = Palette.TextPrimary,
    weight: FontWeight = FontWeight.Normal,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = textStyle(size, color, weight),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}
