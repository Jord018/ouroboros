package com.ouroboros.app

import android.content.Context
import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SnakeLoopTest {
    /** One bitmap is reused for a whole loop, so a frame of another size would crash the decoder. */
    @Test
    fun everyLoopHasFramesOfOneSize() {
        // What the overlay can play over an app that has its own snake.
        val dressed = (Skin.entries - Skin.RAINBOW).flatMap { skin ->
            (listOf("1", "2", "3", "4", "ball", "startled") + Peek.entries.map { it.loop }).map { skin.folder + it }
        }
        val assets = ApplicationProvider.getApplicationContext<Context>().assets
        for (name in Scenes.indices.flatMap { level -> (0L..3L).map { snakePose(level, LocalDate.ofEpochDay(it)) } } + listOf("ball", "heart", "lock", "startled") + Peek.entries.map { it.loop } + dressed) {
            val files = assets.list("snake/$name").orEmpty()
            assertTrue(name, files.size > 24)
            Peek.entries.find { it.loop == name.substringAfter('/') }?.let { assertEquals(name, it.frames, files.size) }
            val sizes = files.map { file ->
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                assets.open("snake/$name/$file").use { BitmapFactory.decodeStream(it, null, options) }
                options.outWidth to options.outHeight
            }
            assertEquals(name, 1, sizes.toSet().size)
        }
    }
}
