package com.ct200h.launcher.ui.car

import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.ct200h.launcher.R
import com.ct200h.launcher.car.Drive

/** The picture of the car for each way it can be driving. */
@DrawableRes
internal fun renderFor(drive: Drive): Int = when (drive) {
    Drive.ELECTRIC -> R.drawable.car_electric
    Drive.ENGINE -> R.drawable.car_engine
    Drive.REGEN -> R.drawable.car_regen
    Drive.CHARGING -> R.drawable.car_charging
    Drive.READY, Drive.UNKNOWN -> R.drawable.car_ready
}

/**
 * The car as a see-through render on black, with the engine, motor and hybrid battery
 * lit according to where power is going. One picture fades into the next when that changes.
 */
@Composable
fun CarRender(drive: Drive, modifier: Modifier = Modifier) {
    Crossfade(renderFor(drive), modifier, animationSpec = tween(500), label = "car") { picture ->
        Image(
            painterResource(picture),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            alignment = Alignment.Center,
            contentScale = ContentScale.Fit,
        )
    }
}
