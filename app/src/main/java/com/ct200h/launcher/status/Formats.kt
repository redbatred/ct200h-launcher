package com.ct200h.launcher.status

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

private val dateFormat = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH)
private val timeFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)

fun formatDate(d: LocalDate): String = d.format(dateFormat)

fun formatTime(t: LocalTime): String = t.format(timeFormat)

/** "9° outside", or "Snow, -5° outside" when something is falling, or null when the temperature is unknown and the label should be hidden. */
fun formatTemp(celsius: Double?, sky: String? = null): String? {
    if (celsius == null || celsius.isNaN()) return null
    val magnitude = abs(celsius).roundToLong()
    val sign = if (celsius < 0 && magnitude != 0L) "-" else ""
    return (if (sky != null) "$sky, " else "") + "$sign$magnitude° outside"
}
