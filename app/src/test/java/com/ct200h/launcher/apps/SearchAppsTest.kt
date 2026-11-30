package com.ct200h.launcher.apps

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchAppsTest {
    private val apps = listOf(AppEntry("a", "Google Maps"), AppEntry("b", "YouTube Music"), AppEntry("c", "Spotify"), AppEntry("d", "Maps.me"))

    @Test fun anEmptySearchShowsEverything() { assertEquals(apps, searchApps(apps, "")); assertEquals(apps, searchApps(apps, "   ")) }
    @Test fun findsByAnyPartOfTheNameWhateverTheCase() = assertEquals(listOf("b"), searchApps(apps, "MUSIC").map { it.pkg })
    @Test fun namesThatStartWithTheSearchComeFirst() = assertEquals(listOf("d", "a"), searchApps(apps, "maps").map { it.pkg })
    @Test fun nothingMatchingGivesNothing() = assertEquals(emptyList<AppEntry>(), searchApps(apps, "zzz"))
}
