package com.ouroboros.app

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.ShapeDrawable
import android.graphics.drawable.shapes.RectShape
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
import androidx.annotation.DrawableRes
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

        /** For each of [NUDGE_AT], the visits that take turns. */
        val VISITS = listOf(
            listOf(Visit(), Visit(Peek.TOP), Visit(ball = true), Visit(Peek.DANCE), Visit(Peek.YAWN), Visit(mirrored = true), Visit(Peek.MOLE), Visit(Peek.TOP, mirrored = true)),
            listOf(Visit(Peek.RIGHT), Visit(Peek.BOTTOM), Visit(Peek.NO), Visit(Peek.NOD), Visit(Peek.RIGHT, mirrored = true), Visit(Peek.NO, mirrored = true)),
        )
    }

    /** Peeks over an edge, plays with a ball at the bottom, or else crawls past. [mirrored]: from the other side. */
    private class Visit(val peek: Peek? = null, val mirrored: Boolean = false, val ball: Boolean = false)

    private val windows = service.getSystemService(WindowManager::class.java)
    private var view: View? = null
    private var visiting = false
    private var rebuild: (() -> Unit)? = null

    /** Set before [show] or [nudge]: which snake comes. */
    var skin = Skin.RAINBOW

    // How often each nudge has come, so that its visits take turns.
    private val visits = IntArray(NUDGE_AT.size)

    /** A visit at the edge of the screen: 0 halfway, 1 near the limit. Touches go straight through, so scrolling carries on. */
    fun nudge(index: Int) {
        if (view != null) return
        // A pop-up may have pictures for some skins only: the others skip it.
        val drawn = VISITS[index].filter { it.peek == null || !service.assets.list("snake/${skin.folder}${it.peek.loop}").isNullOrEmpty() }
        val visit = drawn[visits[index]++ % drawn.size]
        val peek = visit.peek
        // The short side, so that a phone held sideways does not get a snake taller than the screen.
        val side = service.resources.displayMetrics.run { min(widthPixels, heightPixels) }
        val line2 = service.getString(if (index == 0) R.string.nudge_half else R.string.nudge_almost)
        val visitor = when {
            peek != null -> PeekView(service, skin, peek, visit.mirrored, line2, onDone = ::hide)
            visit.ball -> BallView(service, skin, line2, onDone = ::hide)
            else -> CrawlView(service, skin, visit.mirrored, line2, onDone = ::hide)
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            (side * VISIT_HEIGHT).toInt(),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = peek?.gravity ?: Gravity.BOTTOM
            y = if (peek == null) side / 6 else 0
            toTheEdges() // the neck is cut off there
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
        val snake = WarningView(service, skin, pose, service.getString(title), line2, onDone = { invite(pose, line2) })
        snake.setOnClickListener { hide() }
        snake.contentDescription = service.getString(R.string.overlay_description)
        snake.background = scrim()
        windows.addView(snake, dimmedParams())
        view = snake
    }

    /** Covers the app, so a touch or swipe closes the snake instead of pressing something in the dimmed app. */
    private fun dimmedParams() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply {
        toTheEdges()
        windowAnimations = android.R.style.Animation_Toast // a plain fade
    }

    /** Up to the real edge of the glass, behind the system bars and the camera. */
    private fun WindowManager.LayoutParams.toTheEdges() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) fitInsetsTypes = 0
    }

    /**
     * Dark enough to read the title over a clip with white captions, but light at the top: this window lies over
     * the notifications that pop up there, and a message must stay readable. The system's own dimming cannot do that.
     */
    private fun scrim() = ShapeDrawable(RectShape()).apply {
        shaderFactory = object : ShapeDrawable.ShaderFactory() {
            override fun resize(width: Int, height: Int) = LinearGradient(
                0f, 0f, 0f, height.toFloat(),
                intArrayOf(0x33000000, 0x33000000, 0xC7000000.toInt()), floatArrayOf(0f, 0.28f, 0.42f), Shader.TileMode.CLAMP,
            )
        }
    }

    /**
     * After the warning (not when it was tapped away): offer a way out. The first one also offers the focus
     * game; later ones ([pose] set) keep the tired snake that just warned. Ignored cards leave on their own.
     */
    private fun invite(pose: String?, minutesLine: String) {
        hide()
        val metrics = service.resources.displayMetrics
        val dp = metrics.density
        // Sideways there is no room for the buttons below the snake, so they go beside it.
        val sideways = metrics.widthPixels > metrics.heightPixels
        val card = LinearLayout(service).apply {
            orientation = if (sideways) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setOnClickListener { hide() }
            // The window goes under the system bars, the buttons must not.
            setOnApplyWindowInsetsListener { v, bars ->
                @Suppress("DEPRECATION")
                v.setPadding(bars.systemWindowInsetLeft, 0, bars.systemWindowInsetRight, bars.systemWindowInsetBottom)
                bars
            }
        }
        val buttons = LinearLayout(service).apply { orientation = LinearLayout.VERTICAL }
        val picture = InviteView(service, skin, pose, if (pose == null) service.getString(R.string.invite_line) else minutesLine, onDone = ::hide)
        val tall = ((if (sideways) metrics.heightPixels * 0.85f else metrics.widthPixels.toFloat()) * INVITE_HEIGHT).toInt()
        val wide = if (sideways) 0 else LinearLayout.LayoutParams.MATCH_PARENT
        card.addView(picture, LinearLayout.LayoutParams(wide, tall, if (sideways) 1f else 0f))
        card.addView(buttons, LinearLayout.LayoutParams(wide, LinearLayout.LayoutParams.WRAP_CONTENT, if (sideways) 1f else 0f))
        fun button(text: Int, colour: Int, textColour: Int, edge: Int = colour, onClick: () -> Unit) = buttons.addView(
            Button(service).apply {
                setText(text)
                isAllCaps = false
                textSize = 17f
                typeface = resources.getFont(R.font.mitr_medium)
                setTextColor(textColour)
                stateListAnimator = null
                background = GradientDrawable().apply {
                    setColor(colour)
                    cornerRadius = 28 * dp
                    setStroke((1.5f * dp).toInt(), edge)
                }
                setOnClickListener { onClick() }
            },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                setMargins((32 * dp).toInt(), (12 * dp).toInt(), (32 * dp).toInt(), 0)
            },
        )
        // One pink button: the game when it is offered, else the way out.
        button(R.string.leave_app, if (pose == null) CREAM else PINK, if (pose == null) PLUM else Color.WHITE) {
            hide()
            service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        }
        if (pose == null) button(R.string.game_play, PINK, Color.WHITE) {
            hide()
            service.startActivity(Intent(service, GameActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        button(R.string.game_later, PLUM, Color.WHITE, edge = Color.argb(140, 255, 244, 222)) { hide() }
        card.background = scrim()
        windows.addView(card, dimmedParams())
        view = card
        rebuild = { invite(pose, minutesLine) }
    }

    /** The card is laid out for one way of holding the phone; the snakes measure themselves in every frame. */
    fun onTurned() {
        rebuild?.invoke()
    }

    fun hide() {
        view?.let { windows.removeView(it) }
        view = null
        visiting = false
        rebuild = null
    }
}

// Heights of the windows and pictures as shares of the side that sizes everything in them.
private const val VISIT_HEIGHT = 0.85f
private const val INVITE_HEIGHT = 0.95f

// Plain numbers: Color.rgb() here would break the unit tests that run without Android.
private val PLUM = 0xFF25123F.toInt()
private val CREAM = 0xFFFFF4DE.toInt()
private val PINK = 0xFFD81E6B.toInt()
private val MUTED = 0xFF6B5D7E.toInt()
private val ASHES = intArrayOf(0xFF8C84AA.toInt(), 0xFF6E6591.toInt(), 0xFF585082.toInt(), 0xFF3E3769.toInt())

/**
 * The snake dresses for the app it comes to. [folder] is where its loops are in assets/snake, [strip] is the straight
 * snake for the ring, [rim] the colours around badges and bubbles, from its head to its tail. A [tint] (a colour matrix)
 * dyes the pictures of another skin while drawing, which costs no space in the app.
 */
enum class Skin(val folder: String, @DrawableRes val strip: Int, val rim: IntArray, val tint: FloatArray? = null) {
    RAINBOW("", R.drawable.snake_strip, intArrayOf(0xFFFFC83D.toInt(), 0xFFF35266.toInt(), 0xFFAB2DB7.toInt(), 0xFF5049DE.toInt())),
    FACEBOOK("fb/", R.drawable.snake_strip_fb, intArrayOf(0xFF7CC0FF.toInt(), 0xFF2F80F5.toInt(), 0xFF1D3F9C.toInt())),
    TIKTOK("tt/", R.drawable.snake_strip_tt, intArrayOf(0xFF7DEBEF.toInt(), 0xFF45464F.toInt(), 0xFFF5304F.toInt())),

    /** TikTok's in black and white. */
    X(
        "tt/", R.drawable.snake_strip_tt, intArrayOf(0xFFE7E9EA.toInt(), 0xFF71767B.toInt(), 0xFF16181C.toInt()),
        floatArrayOf(
            0.245f, 0.822f, 0.083f, 0f, -8f,
            0.245f, 0.822f, 0.083f, 0f, -8f,
            0.245f, 0.822f, 0.083f, 0f, -8f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),

    /** Facebook's with its blue turned orange; white stays white. */
    REDDIT(
        "fb/", R.drawable.snake_strip_fb, intArrayOf(0xFFFFB08A.toInt(), 0xFFFF4500.toInt(), 0xFF8A2000.toInt()),
        floatArrayOf(
            0f, 0f, 1f, 0f, 0f,
            0.5f, 0.7f, -0.2f, 0f, 0f,
            1.2f, 0.1f, -0.3f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
}

fun skinFor(app: String) = when (app) {
    "com.facebook.katana" -> Skin.FACEBOOK
    "com.zhiliaoapp.musically", "com.ss.android.ugc.trill" -> Skin.TIKTOK
    "com.twitter.android" -> Skin.X
    "com.reddit.frontpage" -> Skin.REDDIT
    else -> Skin.RAINBOW
}

private fun Int.withAlpha(alpha: Int) = Color.argb(alpha, Color.red(this), Color.green(this), Color.blue(this))

/** A view that plays [loop] in the colours of [skin], if any, draws itself for [showMs] and then calls [onDone]. */
private abstract class SnakeView(
    context: Context,
    protected val skin: Skin,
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
            val frames = withContext(Dispatchers.IO) { SnakeFrames(context.assets, skin.folder + loop) }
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

    private val dye = skin.tint?.let { ColorMatrixColorFilter(it) }

    /** Whatever [draw] draws with [paint] gets the colours of [skin]. Only for pictures of the snake. */
    protected fun dyed(alpha: Int = 255, draw: () -> Unit) {
        paint.alpha = alpha
        paint.colorFilter = dye
        draw()
        paint.colorFilter = null
    }

    /** The current [frame], or its mirror image in the middle of the view. */
    protected fun drawSnake(canvas: Canvas, picture: Bitmap, where: RectF, mirrored: Boolean) = dyed {
        canvas.save()
        if (mirrored) canvas.scale(-1f, 1f, width / 2f, 0f)
        canvas.drawBitmap(picture, null, where, paint)
        canvas.restore()
    }

    /** 0 to 1 while [shownMs] goes from [from] to [to], a little past 1 on the way. */
    protected fun pop(from: Float, to: Float) = OVERSHOOT.getInterpolation(((shownMs - from) / (to - from)).coerceIn(0f, 1f))

    protected val heavy: Typeface = resources.getFont(R.font.mitr_semibold)
    protected val medium: Typeface = resources.getFont(R.font.mitr_medium)
    private var disc: Bitmap? = null

    /**
     * What is behind the snake never changes, so [draw] runs once, at full size with the middle at 0,0, and the
     * picture is used again for every frame: the wavy rim and the 64 petals are slow to draw. [shown] scales it.
     */
    protected fun drawDisc(canvas: Canvas, cx: Float, cy: Float, radius: Float, shown: Float, alpha: Int, draw: (Canvas) -> Unit) {
        val size = (2 * radius).toInt() + 2
        // A new one when the phone has been turned.
        val picture = disc?.takeIf { it.width == size } ?: Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also {
            draw(Canvas(it).apply { translate(it.width / 2f, it.height / 2f) })
            disc = it
        }
        val half = picture.width / 2f * shown
        paint.alpha = alpha
        canvas.drawBitmap(picture, null, RectF(cx - half, cy - half, cx + half, cy + half), paint)
    }

    private fun scallops(radius: Float) = Path().apply {
        for (step in 0..360) {
            val angle = step * PI.toFloat() / 180
            val out = radius * (0.965f + 0.035f * cos(20 * angle))
            if (step == 0) moveTo(out, 0f) else lineTo(out * cos(angle), out * sin(angle))
        }
        close()
    }

    /** Sets [paint] up for [text] at [sp], smaller if it would be wider than [maxWidth]. Returns the size in pixels. */
    protected fun fit(text: String, sp: Float, face: Typeface, maxWidth: Float): Float {
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = face
        paint.textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, resources.displayMetrics)
        paint.textSize *= (maxWidth / paint.measureText(text)).coerceAtMost(1f)
        return paint.textSize
    }

    protected fun drawWords(canvas: Canvas, text: String, cx: Float, baseline: Float, sp: Float, face: Typeface, colour: Int, maxWidth: Float) {
        fit(text, sp, face, maxWidth)
        paint.color = colour
        canvas.drawText(text, cx, baseline, paint)
    }

    /** Eight small flowers in a circle, in a drawing where the disc has radius 1. */
    protected fun drawFlowers(canvas: Canvas, colour: Int, away: Float) {
        paint.color = colour
        repeat(8) {
            canvas.save()
            canvas.rotate(it * 45f)
            canvas.translate(0f, -away)
            repeat(8) {
                canvas.rotate(45f)
                canvas.drawOval(-0.022f, -0.1f, 0.022f, -0.02f, paint)
            }
            canvas.restore()
        }
    }

    /** The disc with a wavy rim behind a snake: the colours of its skin, or [grey] once it has given up. */
    protected fun drawBadge(canvas: Canvas, cx: Float, cy: Float, radius: Float, grey: Boolean, shown: Float = 1f, alpha: Int = 255) =
        drawDisc(canvas, cx, cy, radius, shown, alpha) { disc ->
            val corner = 0.7f * radius
            paint.color = Color.BLACK
            paint.shader = LinearGradient(-corner, -corner, corner, corner, if (grey) ASHES else skin.rim, null, Shader.TileMode.CLAMP)
            disc.drawPath(scallops(radius), paint)
            paint.shader = null
            disc.scale(radius, radius)
            paint.color = if (grey) Color.rgb(233, 227, 250) else CREAM
            disc.drawCircle(0f, 0f, 0.86f, paint)
            drawFlowers(disc, if (grey) Color.rgb(212, 202, 242) else Color.rgb(255, 225, 177), 0.68f)
        }

    /** Speech bubble with a rim in the colours of the snake and its lowest point at [bottom], above the head at [tailX]. */
    protected fun drawBubble(canvas: Canvas, cx: Float, bottom: Float, maxWidth: Float, title: String, line2: String, tailX: Float) {
        val dp = resources.displayMetrics.density
        val inside = maxWidth - 40 * dp
        val small = fit(line2, 15f, Typeface.DEFAULT, inside)
        val smallWidth = paint.measureText(line2)
        val large = fit(title, 20f, heavy, inside)
        val half = maxOf(smallWidth, paint.measureText(title)) / 2 + 20 * dp
        val middle = cx.coerceIn(half + 8 * dp, maxOf(half + 8 * dp, width - half - 8 * dp))
        val base = bottom - 18 * dp
        val top = base - (large + small) * 1.35f - 22 * dp
        paint.color = Color.BLACK
        paint.shader = LinearGradient(middle - half, top, middle + half, base, skin.rim, null, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(middle - half, top, middle + half, base, 22 * dp, 22 * dp, paint)
        paint.shader = null
        paint.color = Color.rgb(255, 251, 243)
        val rim = 3 * dp
        canvas.drawRoundRect(middle - half + rim, top + rim, middle + half - rim, base - rim, 19 * dp, 19 * dp, paint)
        // Two dots lead down to the head.
        val x = tailX.coerceIn(middle - half + 30 * dp, middle + half - 30 * dp)
        canvas.drawCircle(x, base + 7 * dp, 5 * dp, paint)
        canvas.drawCircle(x, base + 15 * dp, 3 * dp, paint)
        drawWords(canvas, title, middle, top + 11 * dp + large * 1.05f, 20f, heavy, PLUM, inside)
        drawWords(canvas, line2, middle, base - 11 * dp - small * 0.35f, 15f, Typeface.DEFAULT, MUTED, inside)
    }

    private companion object {
        val OVERSHOOT = OvershootInterpolator(2f)
    }
}

/** Crawls in from the left along the bottom, says hello, and crawls off to the right; [mirrored], the other way. */
private class CrawlView(context: Context, skin: Skin, private val mirrored: Boolean, private val line2: String, onDone: () -> Unit) :
    SnakeView(context, skin, "1", 2f, 7_000f, onDone) {
    private val slowing = DecelerateInterpolator()
    private val speeding = AccelerateInterpolator()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val picture = frame ?: return
        val side = height / VISIT_HEIGHT
        val wide = side * 0.62f
        val tall = wide * picture.height / picture.width
        val stop = side * 0.1f
        val x = -wide + (stop + wide) * slowing.getInterpolation((shownMs / 1_800f).coerceAtMost(1f)) +
            (width - stop) * speeding.getInterpolation(((shownMs - 5_400f) / 1_600f).coerceIn(0f, 1f))
        drawSnake(canvas, picture, RectF(x, height - tall, x + wide, height.toFloat()), mirrored)
        if (shownMs < 1_600f || shownMs > 5_400f) return
        val head = (x + wide * 0.86f).let { if (mirrored) width - it else it }
        val bottom = height - tall - side * 0.01f
        val size = pop(1_600f, 1_950f)
        canvas.scale(size, size, head, bottom)
        drawBubble(canvas, head, bottom, side * 0.8f, context.getString(R.string.nudge_title), line2, head)
    }
}

/** Comes up at the bottom edge, bounces its ball twice, and sinks away again. */
private class BallView(context: Context, skin: Skin, private val line2: String, onDone: () -> Unit) :
    SnakeView(context, skin, "ball", 1f, 6_600f, onDone) {
    private val sinking = AccelerateInterpolator()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val picture = frame ?: return
        val side = height / VISIT_HEIGHT
        val wide = side * 0.62f
        val tall = wide * picture.height / picture.width
        val left = (width - wide) / 2
        val top = height - tall + tall * (1 - pop(0f, 500f) + sinking.getInterpolation(((shownMs - 6_100f) / 500f).coerceIn(0f, 1f)))
        drawSnake(canvas, picture, RectF(left, top, left + wide, top + tall), mirrored = false)
        if (shownMs < 600f || shownMs > 6_000f) return
        val head = left + wide * 0.16f
        val bottom = top - side * 0.01f
        val size = pop(600f, 950f)
        canvas.scale(size, size, head, bottom)
        drawBubble(canvas, width / 2f, bottom, side * 0.8f, context.getString(R.string.nudge_ball), line2, head)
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
    NO("peek_no", 88, Gravity.CENTER, 0.85f, 10..78, R.string.nudge_no, 0.3f, 0.7f, 0.42f, 0.5f, -0.02f),
    YAWN("peek_yawn", 105, Gravity.BOTTOM, 0.85f, 14..94, R.string.nudge_yawn, 0.34f, 0.32f, 0.5f, 0.5f, -0.01f),
    MOLE("peek_mole", 117, Gravity.BOTTOM, 0.85f, 72..108, R.string.nudge_mole, 0.15f, 0.7f, 0.5f, 0.5f, -0.01f),
    DANCE("peek_dance", 113, Gravity.BOTTOM, 0.85f, 14..98, R.string.nudge_dance, 0.21f, 0.58f, 0.5f, 0.5f, -0.01f),
    NOD("peek_nod", 114, Gravity.BOTTOM, 0.85f, 72..102, R.string.nudge_nod, 0.24f, 0.52f, 0.5f, 0.5f, -0.01f),
}

/** [mirrored]: at the left edge, not the right. */
private class PeekView(context: Context, skin: Skin, private val peek: Peek, private val mirrored: Boolean, private val line2: String, onDone: () -> Unit) :
    SnakeView(context, skin, peek.loop, peek.speed, peek.frames * 1000f / FRAMES_PER_SECOND / peek.speed, onDone) {
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val picture = frame ?: return
        // Measured from the right edge, where the neck goes out of the picture.
        val side = height / VISIT_HEIGHT
        val left = width - side * (1 - peek.left)
        val wide = side * peek.wide
        val tall = wide * picture.height / picture.width
        val top = if (peek == Peek.TOP) 0f else height - tall
        drawSnake(canvas, picture, RectF(left, top, left + wide, top + tall), mirrored)
        val msPerFrame = 1000f / FRAMES_PER_SECOND / peek.speed
        val from = peek.talk.first * msPerFrame
        if (shownMs < from || shownMs > peek.talk.last * msPerFrame) return
        fun placed(x: Float) = if (mirrored) width - x else x
        val head = left + wide * peek.headX
        // From the top the bubble would be behind the camera hole. There is room for it above the head.
        val hole = if (peek == Peek.TOP && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) display?.cutout?.safeInsetTop ?: 0 else 0
        val bottom = top + tall * peek.bubbleY + hole * 0.9f
        val size = pop(from, from + 350f)
        canvas.scale(size, size, placed(head), bottom)
        drawBubble(canvas, placed(width - side * (1 - peek.bubbleX)), bottom, side * 0.7f, context.getString(peek.title), line2, placed(head - hole * 1.1f))
    }
}

/** Asks for a break: playing with a ball, or still in the [pose] of the warning before it. */
private class InviteView(context: Context, skin: Skin, private val pose: String?, private val line2: String, onDone: () -> Unit) :
    SnakeView(context, skin, pose ?: "ball", 1f, 15_000f, onDone) {
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val side = height / INVITE_HEIGHT
        val radius = side * 0.37f
        val cy = radius + side * 0.01f
        drawBadge(canvas, cx, cy, radius, grey = pose == "4")
        drawWords(canvas, context.getString(R.string.invite_title), cx, side * 0.85f, 24f, heavy, CREAM, side * 0.86f)
        drawWords(canvas, line2, cx, side * 0.92f, 16f, Typeface.DEFAULT, CREAM, side * 0.86f)
        val picture = frame ?: return
        val scale = min(side * 0.76f / picture.width, side * 0.56f / picture.height)
        val wide = picture.width * scale
        val ground = cy + radius * 0.72f
        drawSnake(canvas, picture, RectF(cx - wide / 2, ground - picture.height * scale, cx + wide / 2, ground), mirrored = false)
    }
}

/**
 * With no [pose]: walks in from the left, curls into a ring around the words, bites its tail, then fades.
 * The art is one straight snake (tail left, head right) bent along the path as a mesh. With a pose: that
 * loop pops up and speaks.
 */
private class WarningView(
    context: Context,
    skin: Skin,
    private val pose: String?,
    private val title: String,
    private val line2: String,
    onDone: () -> Unit,
) : SnakeView(context, skin, pose, 1f, SHOW_MS, onDone) {
    private val snake by lazy { BitmapFactory.decodeResource(resources, skin.strip) }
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
        // The ring has its words inside, the later warnings below the snake: held sideways that one moves up.
        val side = min(width.toFloat(), height / if (pose == null) 1.36f else 1.28f)
        val cy = if (pose == null) height / 2f else min(height / 2f, height - side * 0.8f)
        val fade = ((progress - 0.9f) / 0.1f).coerceIn(0f, 1f)
        val alpha = (255 * (1f - fade)).toInt()
        canvas.scale(1f - 0.3f * fade, 1f - 0.3f * fade, cx, cy)

        val hint = context.getString(R.string.overlay_close)
        if (pose == null) {
            val ring = side * 0.38f
            drawDisc(canvas, cx, cy, ring, 1f, alpha) {
                it.scale(ring, ring)
                paint.color = CREAM
                it.drawCircle(0f, 0f, 0.98f, paint)
                drawFlowers(it, Color.rgb(255, 225, 177), 0.7f)
            }
            drawRing(canvas, cx, cy, ring, progress, alpha)
            drawWords(canvas, title, cx, cy - ring * 0.08f, 24f, heavy, PLUM.withAlpha(alpha), ring * 1.2f)
            drawWords(canvas, line2, cx, cy + ring * 0.16f, 17f, medium, PINK.withAlpha(alpha), ring * 1.2f)
            drawWords(canvas, hint, cx, cy + ring * 0.38f, 14f, Typeface.DEFAULT, MUTED.withAlpha(alpha), ring * 1.1f)
            return
        }
        val radius = side * 0.42f
        val rise = pop(0f, 450f)
        drawBadge(canvas, cx, cy, radius, grey = pose == "4", shown = rise, alpha = alpha)
        // Below the snake: a notification may pop up above it.
        drawWords(canvas, title, cx, cy + radius + side * 0.13f, 28f, heavy, CREAM.withAlpha(alpha), side * 0.9f)
        drawWords(canvas, line2, cx, cy + radius + side * 0.21f, 17f, Typeface.DEFAULT, CREAM.withAlpha(alpha), side * 0.9f)
        frame?.let { picture ->
            val size = min(side * 0.84f / picture.width, side * 0.7f / picture.height) * rise
            val ground = cy + radius * 0.72f
            dyed(alpha) {
                canvas.drawBitmap(picture, null, RectF(cx - picture.width * size / 2, ground - picture.height * size, cx + picture.width * size / 2, ground), paint)
            }
        }
        // A solid pill: the app underneath may have text right here.
        val hintY = cy + radius + side * 0.33f
        val letters = fit(hint, 14f, Typeface.DEFAULT, side * 0.8f)
        val half = paint.measureText(hint) / 2 + letters
        paint.color = PLUM.withAlpha(alpha)
        canvas.drawRoundRect(cx - half, hintY - letters * 1.5f, cx + half, hintY + letters * 0.8f, half, half, paint)
        drawWords(canvas, hint, cx, hintY, 14f, Typeface.DEFAULT, CREAM.withAlpha(alpha), side * 0.8f)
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
        dyed(alpha) { canvas.drawBitmapMesh(snake, COLUMNS, 1, mesh, 0, null, 0, paint) }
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
