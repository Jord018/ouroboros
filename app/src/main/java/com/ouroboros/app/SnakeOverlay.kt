package com.ouroboros.app

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.WindowManager
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.Button
import android.widget.LinearLayout
import androidx.annotation.StringRes
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** True when it is time for the snake: scrolled long enough, and it has rested since last time. */
fun shouldShowSnake(continuousMs: Long, thresholdMinutes: Int, nowMs: Long, lastShownMs: Long?): Boolean {
    val restMs = if (thresholdMinutes <= DEMO_THRESHOLD_MINUTES) 60_000L else 5 * 60_000L
    return continuousMs >= thresholdSeconds(thresholdMinutes) * 1_000L && (lastShownMs == null || nowMs - lastShownMs >= restMs)
}

/** Which warning in a row this is, from 0. Starts over when the last one came before this scroll session. */
fun nextWarning(previous: Int, continuousMs: Long, nowMs: Long, lastShownMs: Long?): Int =
    if (lastShownMs == null || nowMs - lastShownMs > continuousMs) 0 else previous + 1

/** Shares of the limit at which the snake drops by for fun, before any real warning. */
private val NUDGE_AT = listOf(0.5f, 0.85f)

/** How many of [NUDGE_AT] this scroll session has passed; 0 again once the limit is reached and warnings take over. */
fun nudgesDue(continuousMs: Long, thresholdMinutes: Int): Int {
    val share = continuousMs / (thresholdSeconds(thresholdMinutes) * 1_000f)
    // In demo mode the second visit would be cut off by the warning four seconds later.
    val most = if (thresholdMinutes <= DEMO_THRESHOLD_MINUTES) 1 else NUDGE_AT.size
    return if (share >= 1f) 0 else NUDGE_AT.count { share >= it }.coerceAtMost(most)
}

/** Shows the snake above the current app for about nine seconds. Any touch closes it. */
class SnakeOverlay(private val service: AccessibilityService) {
    private companion object {
        // The first warning is the snake biting its tail; it looks worse each time the user scrolls on.
        val WARNINGS = listOf(
            null to R.string.overlay_line1,
            "startled" to R.string.overlay_startled,
            "2" to R.string.overlay_tired,
            "3" to R.string.overlay_dizzy,
            "4" to R.string.overlay_exhausted,
        )
    }

    private val windows = service.getSystemService(WindowManager::class.java)
    private var view: View? = null
    private var visiting = false

    // How often each nudge has come, so that two animations take turns.
    private val visits = IntArray(NUDGE_AT.size)

    /** A visit at the edge of the screen: 0 halfway, 1 near the limit. Touches go straight through, so scrolling carries on. */
    fun nudge(index: Int) {
        if (view != null) return
        val second = visits[index]++ % 2 == 1
        val peek = when {
            index == 1 -> if (second) Peek.BOTTOM else Peek.RIGHT
            second -> Peek.TOP
            else -> null
        }
        val width = service.resources.displayMetrics.widthPixels
        val visitor = if (peek == null) CrawlView(service, onDone = ::hide)
        else PeekView(service, peek, service.getString(if (index == 0) R.string.nudge_half else R.string.nudge_almost), onDone = ::hide)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            (width * 0.85f).toInt(),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = peek?.gravity ?: Gravity.BOTTOM
            y = if (peek == null) width / 6 else 0
            // Up to the real edge of the glass, behind the system bars and the camera: the neck is cut off there.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) fitInsetsTypes = 0
        }
        windows.addView(visitor, params)
        view = visitor
        visiting = true
    }

    fun show(warning: Int, minutes: Int) {
        // A warning matters more than a visit.
        if (visiting) hide()
        if (view != null) return
        val (pose, title) = WARNINGS[warning.coerceAtMost(WARNINGS.lastIndex)]
        val line2 = if (pose == null) service.getString(R.string.overlay_line2) else service.getString(R.string.overlay_minutes, minutes)
        val snake = WarningView(service, pose, service.getString(title), line2, onDone = { invite(pose, line2) })
        snake.setOnClickListener { hide() }
        snake.contentDescription = service.getString(R.string.overlay_description)
        windows.addView(snake, dimmedParams())
        view = snake
    }

    /** Covers the app, so a touch or swipe closes the snake instead of pressing something in the dimmed app. */
    private fun dimmedParams() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_DIM_BEHIND,
        PixelFormat.TRANSLUCENT,
    ).apply { dimAmount = 0.6f }

    /**
     * After the warning (not when it was tapped away): offer a way out. The first one also offers the focus
     * game; later ones ([pose] set) keep the tired snake that just warned. Ignored cards leave on their own.
     */
    private fun invite(pose: String?, minutesLine: String) {
        hide()
        val metrics = service.resources.displayMetrics
        val dp = metrics.density
        val card = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setOnClickListener { hide() }
        }
        card.addView(InviteView(service, pose, if (pose == null) service.getString(R.string.invite_line) else minutesLine, onDone = ::hide), LinearLayout.LayoutParams.MATCH_PARENT, (metrics.widthPixels * 0.95f).toInt())
        fun button(text: Int, colour: Int, textColour: Int, onClick: () -> Unit) = card.addView(
            Button(service).apply {
                setText(text)
                isAllCaps = false
                textSize = 17f
                setTextColor(textColour)
                stateListAnimator = null
                background = GradientDrawable().apply {
                    setColor(colour)
                    cornerRadius = 28 * dp
                }
                setOnClickListener { onClick() }
            },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                setMargins((32 * dp).toInt(), (12 * dp).toInt(), (32 * dp).toInt(), 0)
            },
        )
        val dark = Color.rgb(44, 44, 48)
        button(R.string.leave_app, Color.WHITE, Color.rgb(15, 15, 17)) {
            hide()
            service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        }
        if (pose == null) button(R.string.game_play, dark, Color.WHITE) {
            hide()
            service.startActivity(Intent(service, GameActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        button(R.string.game_later, dark, Color.WHITE) { hide() }
        windows.addView(card, dimmedParams())
        view = card
    }

    fun hide() {
        view?.let { windows.removeView(it) }
        view = null
        visiting = false
    }
}

/** A view that plays assets/snake/[loop], if any, draws itself for [showMs] and then calls [onDone]. */
private abstract class SnakeView(
    context: Context,
    private val loop: String?,
    private val speed: Float,
    private val showMs: Float,
    private val onDone: () -> Unit,
) : View(context) {
    protected val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    protected var frame: Bitmap? = null
    protected var shownMs = 0f
    private var startedMs = 0L
    private val scope = MainScope()

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startedMs = SystemClock.uptimeMillis()
        if (loop == null) return
        scope.launch {
            val frames = withContext(Dispatchers.IO) { SnakeFrames(context.assets, loop) }
            while (true) {
                val index = (shownMs * speed * FRAMES_PER_SECOND / 1000).toInt() % frames.count
                frame = withContext(Dispatchers.Default) { frames.decode(index) }
                delay(1000L / FRAMES_PER_SECOND / 2)
            }
        }
    }

    override fun onDetachedFromWindow() {
        scope.cancel()
        super.onDetachedFromWindow()
    }

    /** Uses the clock, not an animator: the phone's animation speed setting must not shorten or skip the snake. */
    override fun onDraw(canvas: Canvas) {
        val before = shownMs
        shownMs = (SystemClock.uptimeMillis() - startedMs).toFloat().coerceAtMost(showMs)
        tick(before)
        if (shownMs < showMs) postInvalidateOnAnimation()
        else if (before < showMs) post { if (isAttachedToWindow) onDone() }
    }

    protected open fun tick(beforeMs: Float) = Unit

    /** 0 to 1 while [shownMs] goes from [from] to [to], a little past 1 on the way. */
    protected fun pop(from: Float, to: Float) = OVERSHOOT.getInterpolation(((shownMs - from) / (to - from)).coerceIn(0f, 1f))

    /** White speech bubble with its lowest point at [bottom]. [tailX] is where it points; null for no tail. */
    protected fun drawBubble(canvas: Canvas, cx: Float, bottom: Float, maxWidth: Float, title: String, line2: String, tailX: Float?, alpha: Int) {
        val dp = resources.displayMetrics.density
        paint.textAlign = Paint.Align.CENTER
        fun fit(text: String, sp: Float, bold: Boolean): Float {
            paint.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            paint.textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, resources.displayMetrics)
            paint.textSize *= ((maxWidth - 40 * dp) / paint.measureText(text)).coerceAtMost(1f)
            return paint.textSize
        }
        val small = fit(line2, 15f, false)
        val smallWidth = paint.measureText(line2)
        val large = fit(title, 20f, true)
        val half = maxOf(smallWidth, paint.measureText(title)) / 2 + 20 * dp
        val middle = cx.coerceIn(half + 8 * dp, maxOf(half + 8 * dp, width - half - 8 * dp))
        val tail = if (tailX == null) 0f else 9 * dp
        val base = bottom - tail
        val top = base - (large + small) * 1.35f - 20 * dp
        paint.color = Color.argb(alpha, 255, 255, 255)
        canvas.drawRoundRect(middle - half, top, middle + half, base, 22 * dp, 22 * dp, paint)
        if (tailX != null) {
            val x = tailX.coerceIn(middle - half + 30 * dp, middle + half - 30 * dp)
            canvas.drawPath(Path().apply {
                moveTo(x - 10 * dp, base - 1)
                lineTo(x + 10 * dp, base - 1)
                lineTo(x, bottom)
                close()
            }, paint)
        }
        paint.color = Color.argb(alpha, 15, 15, 17)
        canvas.drawText(title, middle, top + 10 * dp + large * 1.05f, paint)
        paint.typeface = Typeface.DEFAULT
        paint.textSize = small
        paint.color = Color.argb(alpha, 95, 95, 102)
        canvas.drawText(line2, middle, base - 10 * dp - small * 0.35f, paint)
    }

    private companion object {
        val OVERSHOOT = OvershootInterpolator(2f)
    }
}

/** Crawls in from the left along the bottom, says hello, and crawls off to the right. */
private class CrawlView(context: Context, onDone: () -> Unit) : SnakeView(context, "1", 2f, 7_000f, onDone) {
    private val slowing = DecelerateInterpolator()
    private val speeding = AccelerateInterpolator()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val picture = frame ?: return
        val wide = width * 0.62f
        val tall = wide * picture.height / picture.width
        val stop = width * 0.1f
        val x = -wide + (stop + wide) * slowing.getInterpolation((shownMs / 1_800f).coerceAtMost(1f)) +
            (width - stop) * speeding.getInterpolation(((shownMs - 5_400f) / 1_600f).coerceIn(0f, 1f))
        paint.alpha = 255
        canvas.drawBitmap(picture, null, RectF(x, height - tall, x + wide, height.toFloat()), paint)
        if (shownMs < 1_600f || shownMs > 5_400f) return
        val head = x + wide * 0.86f
        val bottom = height - tall - width * 0.01f
        val size = pop(1_600f, 1_950f)
        canvas.scale(size, size, head, bottom)
        drawBubble(canvas, head, bottom, width * 0.8f, context.getString(R.string.nudge_title), context.getString(R.string.nudge_half), head, 255)
    }
}

/**
 * One-shot pictures that belong flush against one screen edge. Positions are shares of the screen width
 * ([left], [wide], [bubbleX]) or of the picture ([headX] across, [bubbleY] down); [talk] is in frames.
 */
enum class Peek(
    val loop: String, val frames: Int, val gravity: Int, val speed: Float, val talk: IntRange, @StringRes val title: Int,
    val left: Float, val wide: Float, val headX: Float, val bubbleX: Float, val bubbleY: Float,
) {
    RIGHT("peek_right", 98, Gravity.CENTER, 0.85f, 22..84, R.string.nudge_peek, 0.44f, 0.56f, 0.22f, 0.34f, 0.22f),
    TOP("peek_top", 107, Gravity.TOP, 0.85f, 16..97, R.string.nudge_hanging, 0.38f, 0.6f, 0.2f, 0.34f, 0.5f),
    BOTTOM("peek_bottom", 126, Gravity.BOTTOM, 0.75f, 78..118, R.string.nudge_startled, 0.25f, 0.5f, 0.5f, 0.5f, -0.01f),
}

private class PeekView(context: Context, private val peek: Peek, private val line2: String, onDone: () -> Unit) :
    SnakeView(context, peek.loop, peek.speed, peek.frames * 1000f / FRAMES_PER_SECOND / peek.speed, onDone) {
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val picture = frame ?: return
        val left = width * peek.left
        val wide = width * peek.wide
        val tall = wide * picture.height / picture.width
        val top = if (peek == Peek.TOP) 0f else height - tall
        paint.alpha = 255
        canvas.drawBitmap(picture, null, RectF(left, top, left + wide, top + tall), paint)
        val msPerFrame = 1000f / FRAMES_PER_SECOND / peek.speed
        val from = peek.talk.first * msPerFrame
        if (shownMs < from || shownMs > peek.talk.last * msPerFrame) return
        val head = left + wide * peek.headX
        val bottom = top + tall * peek.bubbleY
        val size = pop(from, from + 350f)
        canvas.scale(size, size, head, bottom)
        drawBubble(canvas, width * peek.bubbleX, bottom, width * 0.7f, context.getString(peek.title), line2, head, 255)
    }
}

/** Asks for a break: playing with a ball, or still in the [pose] of the warning before it. */
private class InviteView(context: Context, private val pose: String?, private val line2: String, onDone: () -> Unit) :
    SnakeView(context, pose ?: "ball", 1f, 15_000f, onDone) {
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val picture = frame ?: return
        val cx = width / 2f
        val scale = min(width * 0.8f / picture.width, width * 0.66f / picture.height)
        val wide = picture.width * scale
        val tall = picture.height * scale
        paint.alpha = 255
        canvas.drawBitmap(picture, null, RectF(cx - wide / 2, height - tall, cx + wide / 2, height.toFloat()), paint)
        // The ball player's head is at its left; the other poses have theirs near the top middle.
        val head = if (pose == null) cx - wide * 0.35f else cx
        val bottom = if (pose == null) height - tall * 0.86f else height - tall - width * 0.02f
        drawBubble(canvas, head, bottom, width * 0.6f, context.getString(R.string.invite_title), line2, head, 255)
    }
}

/**
 * With no [pose]: walks in from the left, curls into a ring around the words, bites its tail, then fades.
 * The art is one straight snake (tail left, head right) bent along the path as a mesh. With a pose: that
 * loop pops up and speaks.
 */
private class WarningView(
    context: Context,
    private val pose: String?,
    private val title: String,
    private val line2: String,
    onDone: () -> Unit,
) : SnakeView(context, pose, 1f, SHOW_MS, onDone) {
    private val snake by lazy { BitmapFactory.decodeResource(resources, R.drawable.snake_strip) }
    private val mesh = FloatArray((COLUMNS + 1) * 2 * 2)

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        Sounds.play(R.raw.snake_in)
        if (pose != null) performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    override fun tick(beforeMs: Float) {
        if (pose != null || beforeMs >= BITE * SHOW_MS || shownMs < BITE * SHOW_MS) return
        Sounds.play(R.raw.snake_bite)
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val progress = shownMs / SHOW_MS
        val cx = width / 2f
        val cy = height / 2f
        val fade = ((progress - 0.9f) / 0.1f).coerceIn(0f, 1f)
        val alpha = (255 * (1f - fade)).toInt()
        canvas.scale(1f - 0.3f * fade, 1f - 0.3f * fade, cx, cy)

        val hintY: Float
        if (pose == null) {
            val ring = width * 0.38f
            drawRing(canvas, cx, cy, ring, progress, alpha)
            drawBubble(canvas, cx, cy + ring * 0.3f, ring * 1.55f, title, line2, null, alpha)
            hintY = cy + ring * 0.52f
        } else {
            val ground = cy + width * 0.43f
            val picture = frame ?: return
            val scale = min(width * 0.8f / picture.width, width * 0.66f / picture.height)
            val size = scale * pop(0f, 450f)
            paint.alpha = alpha
            canvas.drawBitmap(picture, null, RectF(cx - picture.width * size / 2, ground - picture.height * size, cx + picture.width * size / 2, ground), paint)
            if (shownMs > 300f) drawBubble(canvas, cx, ground - picture.height * scale - width * 0.02f, width * 0.86f, title, line2, cx, alpha)
            hintY = ground + width * 0.07f
        }
        val hint = context.getString(R.string.overlay_close)
        paint.typeface = Typeface.DEFAULT
        paint.textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 14f, resources.displayMetrics)
        // A solid pill: the app underneath may have text right here.
        val half = paint.measureText(hint) / 2 + paint.textSize
        paint.color = Color.argb(alpha, 44, 44, 48)
        canvas.drawRoundRect(cx - half, hintY - paint.textSize * 1.5f, cx + half, hintY + paint.textSize * 0.8f, half, half, paint)
        paint.color = Color.argb(alpha, 255, 255, 255)
        canvas.drawText(hint, cx, hintY, paint)
    }

    private fun drawRing(canvas: Canvas, cx: Float, cy: Float, ring: Float, progress: Float, alpha: Int) {
        // The snout travels a straight line to the top of the ring, then once around it to the tail.
        val around = (2 * PI).toFloat() * ring
        val snout = (progress / BITE).coerceAtMost(1f) * (cx + around) +
            ((progress - BITE) / (1f - BITE)).coerceAtLeast(0f) * around * 0.25f
        val length = around / (SNOUT - TAIL_IN_MOUTH)
        val thick = length * snake.height / snake.width
        for (i in 0..COLUMNS) {
            val at = snout + (i.toFloat() / COLUMNS - SNOUT) * length - cx
            // Unit vector pointing out of the ring, or up while still on the line.
            val angle = at.coerceAtLeast(0f) / ring
            val outX = sin(angle)
            val outY = -cos(angle)
            val x = cx + ring * outX + at.coerceAtMost(0f)
            // The wriggle dies out as the body reaches the ring.
            val y = cy + ring * outY + sin(at / ring * 6f) * ring * 0.05f * (-at / ring).coerceIn(0f, 1f)
            val top = i * 2
            val bottom = (COLUMNS + 1 + i) * 2
            mesh[top] = x + outX * thick * SPINE
            mesh[top + 1] = y + outY * thick * SPINE
            mesh[bottom] = x - outX * thick * (1f - SPINE)
            mesh[bottom + 1] = y - outY * thick * (1f - SPINE)
        }
        paint.alpha = alpha
        canvas.drawBitmapMesh(snake, COLUMNS, 1, mesh, 0, null, 0, paint)
    }

    private companion object {
        const val SHOW_MS = 9_500f
        const val COLUMNS = 120

        // The moment, out of 1, when the snake reaches its own tail. The ring then stays for three seconds.
        const val BITE = 0.59f

        // Where things are in snake_strip: the snout and the part of the tail held in the mouth, as
        // shares of its length, and the line that follows the path, as a share of its height.
        const val SNOUT = 0.9825f
        const val TAIL_IN_MOUTH = 0.02f
        const val SPINE = 75f / 205f
    }
}
