package com.ct200h.launcher.car

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RemindersTest {
    private val march = YearMonth.of(2027, 3)

    @Test fun aMonthAndYearCanBeTypedSeveralWays() {
        for (text in listOf("03 2027", "3/2027", "03.2027", "2027-03", " 3 2027 ", "03/27")) assertEquals(text, march, parseDue(text))
    }
    @Test fun nonsenseIsNotADate() { for (text in listOf("", "soon", "13 2027", "0 2027", "03", "2027")) assertNull(text, parseDue(text)) }
    @Test fun aDateIsShownAsMonthAndYear() = assertEquals("March 2027", dueText(march))
    @Test fun aDateIsStoredAndReadBack() = assertEquals(march, parseDue(storeDue(march)))

    private fun said(day: LocalDate) = dueNotice(mapOf(Reminder.SERVICE to march), day)

    @Test fun nothingIsSaidLongBefore() = assertNull(said(LocalDate.of(2027, 1, 20)))
    @Test fun aMonthBeforeItIsAnnounced() {
        val n = said(LocalDate.of(2027, 2, 10))!!
        assertEquals("Service due in March", n.notice.title); assertEquals(false, n.pressing)
    }
    @Test fun inItsMonthItIsPressing() {
        val n = said(LocalDate.of(2027, 3, 12))!!
        assertEquals("Service due this month", n.notice.title); assertEquals(true, n.pressing)
    }
    @Test fun afterItsMonthItIsOverdue() {
        val n = said(LocalDate.of(2027, 4, 2))!!
        assertEquals("Service overdue", n.notice.title); assertEquals("It was due in March 2027.", n.notice.detail); assertEquals(true, n.pressing)
    }
    @Test fun theMostPressingOfSeveralIsTheOneSaid() {
        val n = dueNotice(mapOf(Reminder.SERVICE to YearMonth.of(2027, 5), Reminder.INSURANCE to YearMonth.of(2027, 3)), LocalDate.of(2027, 4, 20))!!
        assertEquals("Insurance overdue", n.notice.title)
    }

    private val ice = Notice("Ice possible", "")
    private val fuel = Notice("Low fuel", "")
    private val soon = Due(Notice("Service due in March", ""), pressing = false)
    private val now = Due(Notice("Service overdue", ""), pressing = true)

    @Test fun theCarsOwnTroubleComesFirst() = assertEquals(fuel, topNotice(fuel, ice, now))
    @Test fun aPressingReminderComesBeforeIce() = assertEquals(now.notice, topNotice(null, ice, now))
    @Test fun iceComesBeforeAReminderThatCanWait() = assertEquals(ice, topNotice(null, ice, soon))
    @Test fun aReminderThatCanWaitShowsWhenNothingElseDoes() = assertEquals(soon.notice, topNotice(null, null, soon))
    @Test fun nothingToSayIsNull() = assertNull(topNotice(null, null, null))

    @Test fun lowFuelLeadsToFuelStations() { assertEquals("petrol station", noticeSearch("Low fuel")); assertNull(noticeSearch("Ice possible")) }

    private val offline = Notice("No internet", "")
    @Test fun noInternetComesBeforeIceAndBeforeADateThatCanWait() {
        assertEquals(offline, topNotice(null, ice, soon, offline))
        assertEquals(offline, topNotice(null, null, soon, offline))
        assertEquals(now.notice, topNotice(null, null, now, offline))
    }
    @Test fun aShortGapInTheConnectionSaysNothing() = assertNull(offlineNotice(offlineForMs = 8_000))
    @Test fun aLastingOneIsSaid() = assertEquals("No internet", offlineNotice(offlineForMs = 20_000)!!.title)
    @Test fun beingOnlineSaysNothing() = assertNull(offlineNotice(offlineForMs = null))
    @Test fun noInternetLeadsToTheNetworkList() { assertEquals(true, noticeOpensNetworks("No internet")); assertEquals(false, noticeOpensNetworks("Low fuel")) }
}
