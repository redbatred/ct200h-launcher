package com.ct200h.launcher.car

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/** The dated things about a car that are easy to forget. */
enum class Reminder(val label: String) { SERVICE("Service"), INSPECTION("Inspection"), INSURANCE("Insurance") }

private val MONTH_FIRST = Regex("""^(\d{1,2})[ ./-]+(\d{4}|\d{2})$""")
private val YEAR_FIRST = Regex("""^(\d{4})[ ./-]+(\d{1,2})$""")

/** A month and year as the owner types it: "03 2027", "3/2027", "03.27" or "2027-03". Null if it is not one. */
internal fun parseDue(text: String): YearMonth? {
    val t = text.trim()
    val (month, year) = MONTH_FIRST.find(t)?.let { it.groupValues[1].toInt() to it.groupValues[2].toInt().let { y -> if (y < 100) 2000 + y else y } }
        ?: YEAR_FIRST.find(t)?.let { it.groupValues[2].toInt() to it.groupValues[1].toInt() }
        ?: return null
    return if (month in 1..12) YearMonth.of(year, month) else null
}

private fun monthName(due: YearMonth) = due.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)

internal fun dueText(due: YearMonth): String = "${monthName(due)} ${due.year}"

internal fun storeDue(due: YearMonth): String = due.toString()

/** A reminder worth showing, and whether it should come before lesser notices. */
data class Due(val notice: Notice, val pressing: Boolean)

/**
 * What to say about the dates the owner has set, or null if none is near. A date is announced from thirty
 * days before its month begins, is pressing during its month, and is overdue after it.
 */
internal fun dueNotice(dates: Map<Reminder, YearMonth>, today: LocalDate): Due? {
    val now = YearMonth.from(today)
    return dates.entries.mapNotNull { (kind, due) ->
        when {
            now > due -> Triple(0, due, Due(Notice("${kind.label} overdue", "It was due in ${dueText(due)}."), pressing = true))
            now == due -> Triple(1, due, Due(Notice("${kind.label} due this month", "It is due by the end of ${monthName(due)}."), pressing = true))
            !today.isBefore(due.atDay(1).minusDays(30)) -> Triple(2, due, Due(Notice("${kind.label} due in ${monthName(due)}", "Set for ${dueText(due)}."), pressing = false))
            else -> null
        }
    }.sortedWith(compareBy<Triple<Int, YearMonth, Due>> { it.first }.thenBy { it.second }).firstOrNull()?.third
}

/**
 * The one line shown beside the date. The car's own trouble first, then a date that is due or overdue,
 * then having no internet (which can be put right there and then), then ice on the road, then a date that
 * is only coming up.
 */
internal fun topNotice(car: Notice?, ice: Notice?, due: Due?, offline: Notice? = null): Notice? =
    car ?: due?.takeIf { it.pressing }?.notice ?: offline ?: ice ?: due?.notice

/** A gap in the connection shorter than this is the hotspot settling, not worth a word. */
private const val OFFLINE_WORTH_SAYING_MS = 15_000L

/** Says the unit has no internet once it has been without for a while. [offlineForMs] is null while online. */
internal fun offlineNotice(offlineForMs: Long?): Notice? =
    if (offlineForMs != null && offlineForMs >= OFFLINE_WORTH_SAYING_MS) Notice("No internet", "The map, the weather and drive times need the hotspot.") else null

/** Whether touching a notice should show the list of Wi-Fi networks. */
internal fun noticeOpensNetworks(title: String): Boolean = title == "No internet"

/** What to look for on the map when a notice is touched, if touching it can help. */
internal fun noticeSearch(title: String): String? = if (title == "Low fuel") "petrol station" else null
