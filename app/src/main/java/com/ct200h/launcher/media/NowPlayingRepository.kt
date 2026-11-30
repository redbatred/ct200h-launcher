package com.ct200h.launcher.media

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Follows whichever app is playing music on the unit. Idle (null) whenever it cannot see one. */
class NowPlayingRepository(private val context: Context) {

    private val component = ComponentName(context, MediaListenerService::class.java)
    private val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
    private val handler = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow<NowPlaying?>(null)
    val state: StateFlow<NowPlaying?> = _state
    private val _artwork = MutableStateFlow<Bitmap?>(null)
    val artwork: StateFlow<Bitmap?> = _artwork

    private var controller: MediaController? = null
    private var listening = false
    private var visible = false

    private val sessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers -> follow(controllers.orEmpty()) }

    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish(readArt = true)
        override fun onPlaybackStateChanged(state: PlaybackState?) = refresh()
        override fun onSessionDestroyed() = refresh()
    }

    private val tick = object : Runnable {
        override fun run() {
            publish()
            if (_state.value?.playing == true) handler.postDelayed(this, 1000)
        }
    }

    fun hasAccess(): Boolean {
        val enabled = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        return enabled?.split(":")?.any { ComponentName.unflattenFromString(it) == component } == true
    }

    /** Re-reads the active sessions. Safe to call at any time, with or without access. */
    fun refresh() {
        visible = true
        if (!hasAccess()) {
            clear()
            return
        }
        try {
            if (!listening) {
                manager.addOnActiveSessionsChangedListener(sessionsListener, component)
                listening = true
            }
            follow(manager.getActiveSessions(component))
        } catch (e: SecurityException) {
            clear()
        }
    }

    /** Stops the once a second progress updates while the home screen is not visible. */
    fun pause() {
        visible = false
        handler.removeCallbacks(tick)
    }

    fun stop() {
        handler.removeCallbacks(tick)
        if (listening) {
            try { manager.removeOnActiveSessionsChangedListener(sessionsListener) } catch (e: Exception) { }
            listening = false
        }
        attach(null)
    }

    fun playPause() {
        val c = controller ?: return
        try {
            if (c.playbackState?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause()
            else c.transportControls.play()
        } catch (e: Exception) { }
    }

    fun next() {
        try { controller?.transportControls?.skipToNext() } catch (e: Exception) { }
    }

    fun previous() {
        try { controller?.transportControls?.skipToPrevious() } catch (e: Exception) { }
    }

    private fun follow(controllers: List<MediaController>) {
        val raws = controllers.map(::rawOf)
        val picked = pickSession(raws)
        attach(if (picked == null) null else controllers[raws.indexOf(picked)])
        publish(readArt = true)
    }

    private fun attach(next: MediaController?) {
        if (controller?.sessionToken == next?.sessionToken) return
        try { controller?.unregisterCallback(callback) } catch (e: Exception) { }
        controller = next
        try { next?.registerCallback(callback, handler) } catch (e: Exception) { controller = null }
    }

    private fun clear() {
        attach(null)
        publish(readArt = true)
    }

    /** Artwork is only re-read when the track changes, never on the progress tick. */
    private fun publish(readArt: Boolean = false) {
        val c = controller
        val now = try { toNowPlaying(c?.let(::rawOf)) } catch (e: Exception) { null }
        _state.value = now
        if (now == null) _artwork.value = null
        else if (readArt) _artwork.value = try { artOf(c?.metadata) } catch (e: Exception) { null }
        handler.removeCallbacks(tick)
        if (visible && now?.playing == true) handler.postDelayed(tick, 1000)
    }

    private fun rawOf(c: MediaController): RawSession {
        val metadata = c.metadata
        val playback = c.playbackState
        val playing = playback?.state == PlaybackState.STATE_PLAYING
        var position = playback?.position ?: 0L
        if (playing && playback != null && playback.lastPositionUpdateTime > 0) {
            val elapsed = SystemClock.elapsedRealtime() - playback.lastPositionUpdateTime
            position += (elapsed * playback.playbackSpeed).toLong()
        }
        return RawSession(
            pkg = c.packageName,
            title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE),
            artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE),
            durationMs = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L,
            positionMs = position,
            playing = playing,
        )
    }

    private fun artOf(metadata: MediaMetadata?): Bitmap? =
        metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
}
