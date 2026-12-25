package com.ouroboros.app

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.annotation.RawRes

/** Short effects. They follow the system sound volume, so a phone on silent stays silent. */
object Sounds {
    private val pool = SoundPool.Builder()
        .setMaxStreams(3)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
    private val loaded = HashMap<Int, Int>()

    /** Call ahead of time: loading is asynchronous and [play] skips a sound that is not ready. */
    fun load(context: Context, @RawRes vararg sounds: Int) {
        sounds.forEach { loaded.getOrPut(it) { pool.load(context.applicationContext, it, 1) } }
    }

    fun play(@RawRes sound: Int) {
        loaded[sound]?.let { pool.play(it, 1f, 1f, 1, 0, 1f) }
    }
}
