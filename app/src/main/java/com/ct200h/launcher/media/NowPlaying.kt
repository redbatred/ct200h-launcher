package com.ct200h.launcher.media

/** What one media session reports, before any cleaning up. */
data class RawSession(
    val pkg: String,
    val title: String?,
    val artist: String?,
    val durationMs: Long,
    val positionMs: Long,
    val playing: Boolean,
)

/** What the now playing card shows. */
data class NowPlaying(
    val pkg: String,
    val title: String,
    val artist: String,
    val progress: Float,
    val playing: Boolean,
)

/** The session the card should follow: one that is playing, otherwise the most recent. */
fun pickSession(sessions: List<RawSession>): RawSession? =
    sessions.firstOrNull { it.playing } ?: sessions.firstOrNull()

/** Null means "nothing playing": no session, or one with no usable title. */
fun toNowPlaying(raw: RawSession?): NowPlaying? {
    val title = raw?.title?.trim().orEmpty()
    if (raw == null || title.isEmpty()) return null
    val progress = if (raw.durationMs <= 0) 0f
    else (raw.positionMs.toFloat() / raw.durationMs).coerceIn(0f, 1f)
    return NowPlaying(raw.pkg, title, raw.artist?.trim().orEmpty(), progress, raw.playing)
}
