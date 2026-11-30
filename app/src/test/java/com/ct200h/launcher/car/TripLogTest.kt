package com.ct200h.launcher.car

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TripLogTest {
    private val drive = Trip(distanceKm = 12.44, durationMs = 23 * 60_000L + 20_000, fuelL = 0.62)

    @Test fun veryShortTripsAreNotKept() {
        assertFalse(worthKeeping(Trip(distanceKm = 0.1, durationMs = 60_000))); assertTrue(worthKeeping(drive))
    }
    @Test fun aKeptTripRecordsDistanceTimeAndConsumption() {
        val p = logTrip(emptyList(), drive, nowMs = 1000L).single()
        assertEquals(12.4, p.km, 0.001); assertEquals(23, p.minutes); assertEquals(5.0, p.l100!!, 0.05); assertEquals(1000L, p.endedAtMs)
    }
    @Test fun newestComesFirstAndOldOnesDropOff() {
        var list = emptyList<PastTrip>()
        for (i in 1..9) list = logTrip(list, drive.copy(distanceKm = i.toDouble()), nowMs = i.toLong())
        assertEquals(6, list.size); assertEquals(9.0, list.first().km, 0.0); assertEquals(4.0, list.last().km, 0.0)
    }
    @Test fun shortTripsLeaveTheListAlone() = assertTrue(logTrip(emptyList(), Trip(distanceKm = 0.05), 1L).isEmpty())
    @Test fun tripsSurviveBeingSaved() {
        val list = logTrip(emptyList(), drive, 5L) + PastTrip(1L, 3.0, 9, null)
        assertEquals(list, decodeTrips(encodeTrips(list)))
    }
    @Test fun damagedSavedTripsGiveAnEmptyList() { assertTrue(decodeTrips("not json").isEmpty()); assertTrue(decodeTrips(null).isEmpty()) }
    @Test fun aTripWithoutFuelDataHasNoConsumption() = assertNull(logTrip(emptyList(), drive.copy(fuelL = null), 1L).single().l100)
    @Test fun aTripEndsAfterFiveMinutesStandingStill() {
        assertFalse(tripOver(idleMs = 4 * 60_000L)); assertTrue(tripOver(idleMs = 5 * 60_000L))
    }
    @Test fun pastTripsReadPlainly() {
        assertEquals("12.4 km in 23 min", pastTripText(PastTrip(1L, 12.4, 23, 5.0)))
        assertEquals("3.0 km in 1 h 5 min", pastTripText(PastTrip(1L, 3.0, 65, null)))
    }
}
