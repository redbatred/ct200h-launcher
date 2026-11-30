package com.ct200h.launcher.launch

import org.junit.Assert.assertEquals
import org.junit.Test

class SlotsTest {
    @Test fun assignedAndInstalledOpensApp() =
        assertEquals(Target.App("a.b"), resolveSlot(Slot.PHONE, "a.b", setOf("a.b")))
    @Test fun unassignedAsksToPick() =
        assertEquals(Target.Pick(Slot.PHONE), resolveSlot(Slot.PHONE, null, setOf("a.b")))
    @Test fun uninstalledAsksToPick() =
        assertEquals(Target.Pick(Slot.CAMERA), resolveSlot(Slot.CAMERA, "gone", setOf("a.b")))
    @Test fun musicPrefersWhatIsPlaying() =
        assertEquals(Target.App("yt"), resolveMusic("yt", "spotify", setOf("yt", "spotify")))
    @Test fun musicFallsBackToAssigned() =
        assertEquals(Target.App("spotify"), resolveMusic(null, "spotify", setOf("spotify")))
    @Test fun musicIgnoresPlayingAppThatIsNotLaunchable() =
        assertEquals(Target.App("spotify"), resolveMusic("ghost", "spotify", setOf("spotify")))
    @Test fun musicWithNothingAsksToPick() =
        assertEquals(Target.Pick(Slot.MUSIC), resolveMusic(null, null, emptySet()))
}
