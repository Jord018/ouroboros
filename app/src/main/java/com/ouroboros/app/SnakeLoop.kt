package com.ouroboros.app

import android.animation.ValueAnimator
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

const val FRAMES_PER_SECOND = 24

/**
 * The pictures of assets/snake/[name], decoded one at a time because a whole loop in memory would take
 * 40 to 75 MB. Android 8 cannot play animated WebP itself, and GIF has no soft edges.
 */
class SnakeFrames(private val assets: AssetManager, private val name: String) {
    private val files = assets.list("snake/$name").orEmpty().sorted()

    // Three in turn: the one on screen and the one being drawn are never written to.
    private val spare = arrayOfNulls<Bitmap>(3)
    private var turn = 0
    val count = files.size

    /** Call off the main thread, one at a time. */
    fun decode(index: Int): Bitmap? {
        val slot = turn++ % spare.size
        val options = BitmapFactory.Options().apply {
            inMutable = true
            inBitmap = spare[slot]
        }
        return assets.open("snake/$name/${files[index]}").use { BitmapFactory.decodeStream(it, null, options) }
            .also {
                spare[slot] = it
                // Sent to the graphics chip now, not in the middle of drawing the next frame.
                it?.prepareToDraw()
            }
    }
}

/** Plays assets/snake/[name] round and round, standing on the bottom edge. */
@Composable
fun SnakeLoop(name: String, modifier: Modifier = Modifier, description: String? = null, running: () -> Boolean = { true }) {
    val assets = LocalContext.current.assets
    val isRunning by rememberUpdatedState(running)
    val frame = remember(name) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(name) {
        val frames = withContext(Dispatchers.IO) { SnakeFrames(assets, name) }
        suspend fun show(index: Int) {
            frame.value = withContext(Dispatchers.Default) { frames.decode(index) }
        }
        show(0)
        // Stands still when the user has turned animations off.
        if (!ValueAnimator.areAnimatorsEnabled()) return@LaunchedEffect
        var index = 0
        while (true) {
            snapshotFlow { isRunning() }.first { it }
            // Carries on from the frame it stopped at. The frame clock also stops while the app is hidden.
            val start = withInfiniteAnimationFrameMillis { it } - index * 1000L / FRAMES_PER_SECOND
            while (isRunning()) {
                val next = withInfiniteAnimationFrameMillis { ((it - start) * FRAMES_PER_SECOND / 1000 % frames.count).toInt() }
                if (next != index) {
                    index = next
                    show(index)
                }
            }
        }
    }
    Canvas(modifier.semantics { if (description != null) contentDescription = description }) {
        val picture = frame.value ?: return@Canvas
        val scale = minOf(size.width / picture.width, size.height / picture.height)
        val drawn = IntSize((picture.width * scale).toInt(), (picture.height * scale).toInt())
        drawImage(
            picture.asImageBitmap(),
            dstOffset = IntOffset(((size.width - drawn.width) / 2).toInt(), (size.height - drawn.height).toInt()),
            dstSize = drawn,
            filterQuality = FilterQuality.Low,
        )
    }
}
