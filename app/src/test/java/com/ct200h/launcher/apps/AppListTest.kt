package com.ct200h.launcher.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppListTest {
    private val all = listOf(AppEntry("z", "zebra"), AppEntry("a", "Alpha"),
        AppEntry("me", "CT200h"), AppEntry("h", "Hidden one"))
    @Test fun sortsByLabelIgnoringCaseAndDropsHiddenAndSelf() =
        assertEquals(listOf("Alpha", "zebra"),
            visibleApps(all, hidden = setOf("h"), self = "me").map { it.label })
    @Test fun emptyInGivesEmptyOut() =
        assertTrue(visibleApps(emptyList(), emptySet(), "me").isEmpty())
}
