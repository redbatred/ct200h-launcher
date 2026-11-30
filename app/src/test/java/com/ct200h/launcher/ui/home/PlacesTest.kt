package com.ct200h.launcher.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class PlacesTest {
    @Test fun showsStreetPartOfAddress() =
        assertEquals("Café Road 12", placeSubtitle("Café Road 12, Old Town, Country"))
    @Test fun singlePartAddressIsShownWhole() = assertEquals("Old Town", placeSubtitle(" Old Town "))
    @Test fun blankAddressPromptsToAdd() = assertEquals("Add address", placeSubtitle("  "))
}
