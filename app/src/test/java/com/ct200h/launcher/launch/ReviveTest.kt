package com.ct200h.launcher.launch

import org.junit.Assert.assertEquals
import org.junit.Test

class ReviveTest {
    @Test fun aHomeScreenThatDiedWhileShowingIsBroughtBack() = assertEquals(true, shouldRevive(wasShowing = true, alive = false))
    @Test fun aHomeScreenThatIsAlreadyBackIsLeftAlone() = assertEquals(false, shouldRevive(wasShowing = true, alive = true))
    @Test fun anotherAppInFrontIsNeverInterrupted() = assertEquals(false, shouldRevive(wasShowing = false, alive = false))
}
