package com.ct200h.launcher.status

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DriveTimeTest {
    @Test fun askingWhereAnAddressIs() = assertEquals(
        "https://nominatim.openstreetmap.org/search?format=json&limit=1&q=Main+Street+5%2C+Town",
        geocodeUrl("Main Street 5, Town"))
    @Test fun readsWhereAnAddressIsAndWhatWasMatched() = assertEquals(
        Found(48.2084, 16.3731, "Main Street 5, Town"),
        parseGeocode("""[{"lat":"48.2084","lon":"16.3731","display_name":"Main Street 5, Town, District, Country"}]"""))

    @Test fun thePlaceNameSearchLooksNearTheCarFirst() = assertEquals(
        "https://photon.komoot.io/api/?limit=1&q=City+School&lat=41.3&lon=19.8",
        placeSearchUrl("City School", 41.3275, 19.8187))
    @Test fun readsAPlaceFoundByName() = assertEquals(
        Found(41.33, 19.82, "City School, Tirana"),
        parsePlaceSearch("""{"features":[{"geometry":{"coordinates":[19.82,41.33]},"properties":{"name":"City School","city":"Tirana"}}]}"""))
    @Test fun aPlaceWithNoNameIsDescribedByItsStreet() = assertEquals(
        Found(41.33, 19.82, "Long Road 4, Tirana"),
        parsePlaceSearch("""{"features":[{"geometry":{"coordinates":[19.82,41.33]},"properties":{"street":"Long Road","housenumber":"4","city":"Tirana"}}]}"""))
    @Test fun noPlaceByThatNameIsNull() { assertNull(parsePlaceSearch("""{"features":[]}""")); assertNull(parsePlaceSearch("x")) }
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
