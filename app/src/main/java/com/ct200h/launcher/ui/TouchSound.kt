package com.ct200h.launcher.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.ct200h.launcher.R

/**
 * How loud the click is, from 0 to 1, given how loud the music is set (0 to 1). It follows the music a
 * little so it can still be heard over it, but stays a quiet tick and never becomes a beep.
 */
internal fun clickLevel(musicShare: Float): Float = (0.15f + 0.35f * musicShare).coerceIn(0.15f, 0.5f)

/**
 * The soft click that answers a touch on a button, as fitted cars do. One short sound, kept ready in
 * memory so it plays the instant a finger lands. Off whenever the owner switches it off.
 */
object TouchSound {
    @Volatile var on = true
    /** How loud the music is set, 0 to 1, kept up to date by the home screen. */
    @Volatile var musicShare = 0.5f
    private var pool: SoundPool? = null
    private var buzzer: android.os.Vibrator? = null
    private var tick = 0

    fun prepare(context: Context) {
        if (pool != null) return
        runCatching {
            val made = SoundPool.Builder().setMaxStreams(2).setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
            ).build()
            tick = made.load(context.applicationContext, R.raw.tick, 1)
            pool = made
        }
        // most head units have nothing to buzz with; where one does, the lightest tick goes with the click
        buzzer = runCatching { context.applicationContext.getSystemService(android.os.Vibrator::class.java)?.takeIf { it.hasVibrator() } }.getOrNull()
    }

    fun play() {
        if (!on) return
        val level = clickLevel(musicShare)
        runCatching { pool?.play(tick, level, level, 1, 0, 1f) }
        if (android.os.Build.VERSION.SDK_INT >= 29) runCatching {
            buzzer?.vibrate(android.os.VibrationEffect.createPredefined(android.os.VibrationEffect.EFFECT_TICK))
        }
    }
}
