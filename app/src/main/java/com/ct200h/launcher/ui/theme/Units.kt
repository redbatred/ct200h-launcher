package com.ct200h.launcher.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** One layout unit in pixels: a hundredth of the screen width. */
fun unitPx(screenWidthPx: Int): Float = screenWidthPx / 100f

/** One layout unit as Dp, provided from the real window width. */
val LocalU = compositionLocalOf<Dp> { 12.dp }

@Composable
fun u(n: Float): Dp = LocalU.current * n

/** A font size in layout units. Ignores the system font scale so proportions hold. */
@Composable
fun usp(n: Float): TextUnit {
    val density = LocalDensity.current
    return (LocalU.current.value * n / density.fontScale).sp
}
