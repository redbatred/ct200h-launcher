package com.ct200h.launcher.launch

import org.junit.Assert.assertEquals
import org.junit.Test

class ReviveTest {
    @Test fun aHomeScreenThatDiedWhileShowingIsBroughtBack() = assertEquals(true, shouldRevive(wasShowing = true, alive = false))
    @Test fun aHomeScreenThatIsAlreadyBackIsLeftAlone() = assertEquals(false, shouldRevive(wasShowing = true, alive = true))
    @Test fun anotherAppInFrontIsNeverInterrupted() = assertEquals(false, shouldRevive(wasShowing = false, alive = false))
}

class MapRetryTest {
    @Test fun aMissingMapIsReopenedQuicklyAtFirst() { assertEquals(2_000L, mapRetryMs(0)); assertEquals(2_000L, mapRetryMs(2)) }
    @Test fun aMapThatKeepsFailingIsTriedOnlyNowAndThen() = assertEquals(30_000L, mapRetryMs(3))
}

class MapWantedTest {
    private fun wanted(onHome: Boolean = true, covered: Boolean = false, away: Boolean = false, ready: Boolean = true, installed: Boolean = true) =
        mapWanted(onHome, covered, away, ready, installed)

    @Test fun theMapBelongsOnAPlainHomeScreen() = assertEquals(true, wanted())
    @Test fun notOnAnotherScreen() = assertEquals(false, wanted(onHome = false))
    @Test fun notUnderThePanelOrAChooser() = assertEquals(false, wanted(covered = true))
    @Test fun notWhileAnotherAppHasJustBeenOpened() = assertEquals(false, wanted(away = true))
    @Test fun notBeforeTheHomeScreenIsReady() = assertEquals(false, wanted(ready = false))
    @Test fun notWithoutAMapApp() = assertEquals(false, wanted(installed = false))
}
