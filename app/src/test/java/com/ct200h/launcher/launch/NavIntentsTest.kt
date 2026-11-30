package com.ct200h.launcher.launch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NavIntentsTest {
    @Test fun googleMapsUsesNavigationScheme() =
        assertEquals("google.navigation:q=Caf%C3%A9%20Road%2012%2C%20Old%20Town",
            navigationUri("Café Road 12, Old Town", GOOGLE_MAPS))
    @Test fun otherAppsUseGeoQuery() =
        assertEquals("geo:0,0?q=Main%20St%20%26%205th", navigationUri("Main St & 5th", "com.waze"))
    @Test fun blankAddressHasNoUri() {
        assertNull(navigationUri("", GOOGLE_MAPS)); assertNull(navigationUri("   ", "com.waze"))
    }
    @Test fun addressIsTrimmed() =
        assertEquals("geo:0,0?q=Home", navigationUri("  Home ", "com.waze"))
}
