package com.ct200h.launcher.status

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeedLimitTest {
    private fun road(limit: String) = """{"elements":[{"type":"way","id":1,"tags":{"highway":"primary","maxspeed":"$limit"}}]}"""

    @Test fun readsAPlainLimit() = assertEquals(50, parseSpeedLimit(road("50")))
    @Test fun readsALimitWithItsUnit() = assertEquals(30, parseSpeedLimit(road("30 km/h")))
    @Test fun convertsMilesPerHour() = assertEquals(48, parseSpeedLimit(road("30 mph")))
    @Test fun wordsAreNotALimit() { assertNull(parseSpeedLimit(road("walk"))); assertNull(parseSpeedLimit(road("none"))) }
    @Test fun noRoadsMeansNoLimit() = assertNull(parseSpeedLimit("""{"elements":[]}"""))
    @Test fun brokenAnswersMeanNoLimit() { assertNull(parseSpeedLimit("")); assertNull(parseSpeedLimit("<html>busy</html>")) }
    @Test fun skipsRoadsWithoutALimit() = assertEquals(
        70, parseSpeedLimit("""{"elements":[{"tags":{"highway":"service"}},{"tags":{"maxspeed":"70"}}]}"""),
    )
    @Test fun theQuestionRoundsThePositionAndAsksNearby() {
        val url = speedLimitUrl(48.208176, 16.373819)
        assertTrue(url.startsWith("https://overpass-api.de/api/interpreter?data="))
        assertTrue(url.contains("48.2082")); assertTrue(url.contains("16.3738")); assertFalse(url.contains("48.208176"))
    }
    @Test fun asksAgainOnlyAfterMovingAWay() {
        assertTrue(movedEnough(null, 48.2, 16.37))
        assertFalse(movedEnough(48.2 to 16.37, 48.2003, 16.37))
        assertTrue(movedEnough(48.2 to 16.37, 48.2020, 16.37))
    }
    @Test fun speedShowsWholeNumbersOrDashes() { assertEquals("52", speedText(51.6)); assertEquals("--", speedText(null)) }
    @Test fun overTheLimitAllowsASmallMargin() {
        assertFalse(overLimit(52.0, 50)); assertTrue(overLimit(56.0, 50)); assertFalse(overLimit(90.0, null)); assertFalse(overLimit(null, 50))
    }
}
