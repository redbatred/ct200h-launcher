package com.ct200h.launcher.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NowPlayingTest {
    private fun raw(pkg: String = "p", title: String? = "T", artist: String? = "A",
                    dur: Long = 200_000, pos: Long = 76_000, playing: Boolean = true) =
        RawSession(pkg, title, artist, dur, pos, playing)

    @Test fun prefersThePlayingSession() =
        assertEquals("b", pickSession(listOf(raw("a", playing = false), raw("b")))!!.pkg)
    @Test fun withNonePlayingTakesTheFirst() =
        assertEquals("a", pickSession(listOf(raw("a", playing = false), raw("b", playing = false)))!!.pkg)
    @Test fun noSessionsIsNull() { assertNull(pickSession(emptyList())); assertNull(toNowPlaying(null)) }
    @Test fun mapsProgress() = assertEquals(0.38f, toNowPlaying(raw())!!.progress, 0.001f)
    @Test fun unknownDurationIsZeroProgress() {
        assertEquals(0f, toNowPlaying(raw(dur = 0))!!.progress, 0f)
        assertEquals(0f, toNowPlaying(raw(dur = -1))!!.progress, 0f)
    }
    @Test fun progressIsClamped() = assertEquals(1f, toNowPlaying(raw(pos = 999_999))!!.progress, 0f)
    @Test fun negativePositionIsZeroProgress() = assertEquals(0f, toNowPlaying(raw(pos = -5))!!.progress, 0f)
    @Test fun missingArtistIsEmpty() = assertEquals("", toNowPlaying(raw(artist = null))!!.artist)
    @Test fun sessionWithoutTitleIsTreatedAsNothingPlaying() {
        assertNull(toNowPlaying(raw(title = null))); assertNull(toNowPlaying(raw(title = "  ")))
    }
}
