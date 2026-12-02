package com.ct200h.launcher.car

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RangeTest {
    private fun past(km: Double, l100: Double?) = PastTrip(endedAtMs = 0, km = km, minutes = 10, l100 = l100)

    @Test fun halfATankAtTheUsualRate() = assertEquals(500, rangeKm(50.0, 4.5))
    @Test fun rangeIsRoundedToTheNearestTen() = assertEquals(90, rangeKm(10.0, 4.9))
    @Test fun noFuelReadingMeansNoRange() = assertNull(rangeKm(null, 4.5))
    @Test fun rangeIsWordedAsAnEstimate() { assertEquals("About 500 km left", rangeText(500)); assertNull(rangeText(null)) }

    @Test fun usualRateIsTheCarsTypicalFigureUntilTripsSayOtherwise() = assertEquals(4.5, usualL100(emptyList(), null), 0.001)
    @Test fun usualRateWeighsLongTripsMore() =
        assertEquals(5.0, usualL100(listOf(past(90.0, 4.8), past(10.0, 6.8)), null), 0.001)
    @Test fun tripsWithoutAFuelFigureAreLeftOut() =
        assertEquals(6.0, usualL100(listOf(past(50.0, null), past(20.0, 6.0)), null), 0.001)
    @Test fun withNoHistoryTheCurrentTripCounts() = assertEquals(5.2, usualL100(emptyList(), 5.2), 0.001)
    @Test fun aSillyFigureIsIgnored() = assertEquals(4.5, usualL100(listOf(past(5.0, 0.4)), 40.0), 0.001)

    @Test fun voltageIsShownToOneDecimal() { assertEquals("14.1 V", voltsText(14.13)); assertEquals("--", voltsText(null)) }
}
