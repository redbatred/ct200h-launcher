package com.ct200h.launcher.status

import org.junit.Assert.assertEquals
import org.junit.Test

class WifiListTest {
    private fun seen(name: String, dbm: Int, secured: Boolean = true) = Seen(name, dbm, secured)

    @Test fun `the same network heard twice is listed once at its strongest`() {
        val list = networks(listOf(seen("Phone", -80), seen("Phone", -50)), saved = emptySet(), current = null)
        assertEquals(listOf(Network("Phone", bars = 4, secured = true, saved = false, connected = false)), list)
    }

    @Test fun `networks with no name are left out`() {
        assertEquals(emptyList<Network>(), networks(listOf(seen("", -40)), emptySet(), null))
    }

    @Test fun `the connected network comes first, then saved ones, then the strongest`() {
        val list = networks(
            listOf(seen("Cafe", -40), seen("Phone", -70), seen("Garage", -85), seen("Neighbour", -60)),
            saved = setOf("Phone", "Garage"), current = "Garage",
        )
        assertEquals(listOf("Garage", "Phone", "Cafe", "Neighbour"), list.map { it.name })
        assertEquals(true, list[0].connected)
        assertEquals(true, list[1].saved)
    }

    @Test fun `quotes around the connected name are ignored`() {
        val list = networks(listOf(seen("Phone", -60)), emptySet(), current = "\"Phone\"")
        assertEquals(true, list.single().connected)
    }

    @Test fun `signal strength becomes one to four bars`() {
        assertEquals(listOf(4, 3, 2, 1), listOf(-50, -62, -72, -90).map { bars(it) })
    }

    @Test fun `each network says what a touch will do`() {
        assertEquals("Connected", Network("a", 4, true, true, true).status())
        assertEquals("Saved", Network("a", 4, true, true, false).status())
        assertEquals("Needs a password", Network("a", 4, true, false, false).status())
        assertEquals("Open", Network("a", 4, false, false, false).status())
    }

    @Test fun `a password must be at least eight characters`() {
        assertEquals(false, passwordOk("1234567"))
        assertEquals(true, passwordOk("12345678"))
    }
}
