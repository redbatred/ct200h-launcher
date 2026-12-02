package com.ct200h.launcher.ui.car

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.ct200h.launcher.car.CarState
import com.ct200h.launcher.car.PastTrip
import com.ct200h.launcher.car.pastTripText
import com.ct200h.launcher.car.Drive
import com.ct200h.launcher.car.Link
import com.ct200h.launcher.car.consumptionText
import com.ct200h.launcher.car.distanceText
import com.ct200h.launcher.car.durationText
import com.ct200h.launcher.car.percentText
import com.ct200h.launcher.car.rangeKm
import com.ct200h.launcher.car.shareText
import com.ct200h.launcher.car.rangeText
import com.ct200h.launcher.car.usualL100
import com.ct200h.launcher.car.voltsText
import com.ct200h.launcher.car.tempText
import com.ct200h.launcher.ui.home.TopLine
import com.ct200h.launcher.ui.home.plainClick
import com.ct200h.launcher.ui.theme.Label
import com.ct200h.launcher.ui.theme.Palette
import com.ct200h.launcher.ui.theme.u

/** The headline under the car, and the quieter line beneath it. */
internal fun carHeadline(state: CarState): Pair<String, String> = when (state.link) {
    Link.NOT_SET -> "No OBD plug chosen" to "Choose your plug in settings to see the battery, fuel and energy flow."
    Link.NO_PERMISSION -> "Bluetooth is not allowed" to "Allow it under OBD plug in settings."
    Link.CONNECTING -> "Looking for the car" to "The plug answers once the car is switched on."
    Link.CONNECTED ->
        if (state.drive == Drive.UNKNOWN) "Waiting for the car" to ""
        else state.drive.label to when (state.drive) {
            Drive.ELECTRIC -> "The battery is driving the wheels."
            Drive.ENGINE -> "The engine is driving the wheels."
            Drive.REGEN -> "Slowing down is charging the battery."
            Drive.CHARGING -> "The engine is running while you are stopped."
            else -> ""
        }
}

@Composable
fun CarScreen(date: String, temp: String?, time: String, state: CarState, trips: List<PastTrip>, onResetTrip: () -> Unit) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(u(1.7f))) {
        TopLine(date, temp, time)
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(u(1.6f))) {
            Column(Modifier.weight(1.62f).fillMaxHeight()) {
                // With no car connected the car can be tapped to step through the modes.
                val live = state.link == Link.CONNECTED
                var preview by remember { mutableStateOf<Drive?>(null) }
                val shown = if (live) state.drive else preview ?: Drive.READY
                CarRender(
                    shown,
                    if (live) state.readings.batteryPct else null,
                    if (live) state.readings.speedKmh else previewSpeed(shown),
                    Modifier.weight(1f).fillMaxWidth().then(
                        if (live) Modifier else Modifier.plainClick("Preview next drive mode", feedback = false) { preview = nextPreview(preview) },
                    ),
                )
                val (headline, detail) = when {
                    // a notice takes the headline while it applies; the drive mode returns when it clears
                    live && com.ct200h.launcher.car.notice(state.readings) != null -> com.ct200h.launcher.car.notice(state.readings)!!.let { it.title to it.detail }
                    live -> carHeadline(state)
                    preview != null -> shown.label to "Preview. Tap for the next mode, drag to look round the car."
                    else -> carHeadline(state).let { it.first to it.second + " Tap the car for a preview, drag to look round it." }
                }
                // the words change with a short cross fade, in step with the light moving through the car
                AnimatedContent(
                    headline to detail,
                    Modifier.padding(start = u(1f), bottom = u(1.6f)),
                    transitionSpec = { fadeIn(tween(420, delayMillis = 120)) togetherWith fadeOut(tween(220)) },
                    label = "mode",
                ) { (title, line) ->
                    Column {
                        Label(title, 2.6f, Palette.TextPrimary, FontWeight.Medium)
                        Spacer(Modifier.height(u(0.6f)))
                        Label(line, 1.5f, Palette.TextSecondary, maxLines = 2)
                    }
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(u(1.6f))) {
                Column(
                    Modifier.weight(1f).fillMaxWidth()
                        .clip(RoundedCornerShape(u(2f))).background(Palette.Card)
                        .padding(u(2f)),
                    verticalArrangement = Arrangement.SpaceEvenly,
                ) {
                    Meter("Hybrid battery", state.readings.batteryPct, Palette.Accent)
                    Meter("Fuel", state.readings.fuelPct, Palette.TextPrimary)
                    // how far the fuel should go and the 12 V battery, once the car reports them
                    val range = rangeText(rangeKm(state.readings.fuelPct, usualL100(trips, state.trip.averageL100())))
                    val volts = state.readings.volts
                    if (range != null || volts != null) Row(verticalAlignment = Alignment.CenterVertically) {
                        Label(range ?: "", 1.5f, Palette.TextSecondary, modifier = Modifier.weight(1f))
                        if (volts != null) {
                            Label("12 V battery", 1.5f, Palette.TextSecondary)
                            Spacer(Modifier.width(u(1f)))
                            Label(voltsText(volts), 1.5f, Palette.TextPrimary, FontWeight.Medium)
                        }
                    }
                }
                Column(
                    Modifier.weight(1.15f).fillMaxWidth()
                        .clip(RoundedCornerShape(u(2f))).background(Palette.Card)
                        .padding(u(2f)),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Label("This trip", 1.5f, Palette.TextSecondary, modifier = Modifier.weight(1f))
                        Label(
                            "Reset", 1.5f, Palette.TextSoft,
                            modifier = Modifier.plainClick("Reset trip", onResetTrip)
                                .padding(horizontal = u(1f), vertical = u(1.2f)),
                        )
                    }
                    Row {
                        Figure(distanceText(state.trip.distanceKm), "Distance", Modifier.weight(1.4f))
                        Figure(durationText(state.trip.durationMs), "Time", Modifier.weight(1.8f))
                    }
                    Row {
                        Figure(consumptionText(state.trip.averageL100()), "Average", Modifier.weight(1.4f))
                        // how much of the trip the petrol engine sat out
                        Figure(shareText(state.trip.electricShare()), "Electric", Modifier.weight(1f))
                        Figure(tempText(state.readings.coolantC), "Engine", Modifier.weight(0.8f))
                    }
                }
                if (trips.isNotEmpty()) Column(
                    Modifier.weight(0.8f).fillMaxWidth()
                        .clip(RoundedCornerShape(u(2f))).background(Palette.Card)
                        .padding(horizontal = u(2f), vertical = u(1.4f)),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Label("Earlier trips", 1.4f, Palette.TextSecondary)
                    trips.take(2).forEach { past ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Label(pastTripText(past), 1.5f, Palette.TextPrimary, modifier = Modifier.weight(1f), maxLines = 1)
                            Label(past.l100?.let { "%.1f l/100".format(java.util.Locale.US, it) } ?: "", 1.4f, Palette.TextSecondary)
                        }
                    }
                }
            }
        }
    }
}

/** A named level from empty to full. An unknown level shows an empty track and "--". */
@Composable
private fun Meter(name: String, percent: Double?, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(u(1.1f))) {
        Row(verticalAlignment = Alignment.Bottom) {
            Label(name, 1.6f, Palette.TextSecondary, modifier = Modifier.weight(1f).alignByBaseline())
            Label(percentText(percent), 2.4f, Palette.TextPrimary, FontWeight.SemiBold, Modifier.alignByBaseline())
        }
        Box(Modifier.fillMaxWidth().height(u(0.5f)).clip(CircleShape).background(Palette.Track)) {
            val level by animateFloatAsState(
                ((percent ?: 0.0) / 100.0).coerceIn(0.0, 1.0).toFloat(), tween(900, easing = FastOutSlowInEasing), label = "level",
            )
            Box(Modifier.fillMaxHeight().fillMaxWidth(level).clip(CircleShape).background(color))
        }
    }
}

@Composable
private fun Figure(value: String, name: String, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(u(0.2f))) {
        Label(value, 1.9f, Palette.TextPrimary, FontWeight.SemiBold)
        Label(name, 1.4f, Palette.TextSecondary)
    }
}
