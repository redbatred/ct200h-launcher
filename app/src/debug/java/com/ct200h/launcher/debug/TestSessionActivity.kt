package com.ct200h.launcher.debug

import android.app.Activity
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Bundle
import android.os.SystemClock

/** Debug builds only. Publishes a media session with known values, with no audio. */
class TestSessionActivity : Activity() {

    private var track = 0
    private val titles = listOf(
        "Low Tide" to "Marlowe Kids",
        "A deliberately very long song title that cannot possibly fit on one line of the card" to "",
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val s = MediaSession(applicationContext, "ct200h-test")
        session = s
        s.setCallback(object : MediaSession.Callback() {
            override fun onPlay() = publish(s, true)
            override fun onPause() = publish(s, false)
            override fun onSkipToNext() { track = (track + 1) % titles.size; publish(s, true) }
            override fun onSkipToPrevious() { track = (track + titles.size - 1) % titles.size; publish(s, true) }
        })
        s.isActive = true
        publish(s, true)
        finish()
    }

    private fun publish(s: MediaSession, playing: Boolean) {
        val (title, artist) = titles[track]
        s.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, artist.ifEmpty { null })
                .putLong(MediaMetadata.METADATA_KEY_DURATION, 200_000L)
                .build()
        )
        s.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS
                )
                .setState(
                    if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                    76_000L, 1f, SystemClock.elapsedRealtime(),
                )
                .build()
        )
    }

    companion object {
        /** Held so the session outlives the activity for the length of the test. */
        @JvmStatic private var session: MediaSession? = null
    }
}
