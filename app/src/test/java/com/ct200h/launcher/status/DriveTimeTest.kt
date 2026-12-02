package com.ct200h.launcher.status

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DriveTimeTest {
    @Test fun askingWhereAnAddressIs() = assertEquals(
        "https://nominatim.openstreetmap.org/search?format=json&limit=1&q=Main+Street+5%2C+Town",
        geocodeUrl("Main Street 5, Town"))
    @Test fun readsWhereAnAddressIs() =
        assertEquals(48.2084 to 16.3731, parseGeocode("""[{"lat":"48.2084","lon":"16.3731","name":"x"}]"""))
    @Test fun anAddressNobodyKnowsIsNull() { assertNull(parseGeocode("[]")); assertNull(parseGeocode("oops")) }

    @Test fun askingForARoutePutsLongitudeFirstAndRoundsThePosition() = assertEquals(
        "https://router.project-osrm.org/route/v1/driving/16.373,48.209;16.338,48.187?overview=false",
        routeUrl(48.20851, 16.37253, 48.1865, 16.3378))
    @Test fun readsHowLongTheDriveIs() =
        assertEquals(687.4, parseRouteSeconds("""{"code":"Ok","routes":[{"duration":687.4,"distance":3920.1}]}""")!!, 0.01)
    @Test fun noRouteIsNull() { assertNull(parseRouteSeconds("""{"code":"NoRoute","routes":[]}""")); assertNull(parseRouteSeconds("")) }

    @Test fun shortDrivesAreShownInMinutesRoundedUp() { assertEquals("12 min", driveTimeText(687.4)); assertEquals("1 min", driveTimeText(20.0)) }
    @Test fun longDrivesShowHours() = assertEquals("1 h 05 min", driveTimeText(3900.0))
    @Test fun noAnswerShowsNothing() = assertNull(driveTimeText(null))

    @Test fun aFirstQuestionIsAlwaysDue() = assertEquals(true, routeDue(null, 0L, 48.0, 16.0, nowMs = 1))
    @Test fun standingStillItIsAskedAgainAfterFiveMinutes() {
        assertEquals(false, routeDue(48.0 to 16.0, 0L, 48.0, 16.0, nowMs = 4 * 60_000L))
        assertEquals(true, routeDue(48.0 to 16.0, 0L, 48.0, 16.0, nowMs = 6 * 60_000L))
    }
    @Test fun havingMovedHalfAKilometreItIsAskedAgainButNotMoreThanOnceAMinute() {
        assertEquals(true, routeDue(48.0 to 16.0, 0L, 48.006, 16.0, nowMs = 61_000L))
        assertEquals(false, routeDue(48.0 to 16.0, 0L, 48.006, 16.0, nowMs = 30_000L))
        assertEquals(false, routeDue(48.0 to 16.0, 0L, 48.001, 16.0, nowMs = 61_000L))
    }
}
