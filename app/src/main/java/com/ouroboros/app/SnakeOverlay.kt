package com.ouroboros.app

import android.accessibilityservice.AccessibilityService
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** True when it is time for the snake: scrolled long enough, and it has rested since last time. */
fun shouldShowSnake(continuousMs: Long, thresholdMinutes: Int, nowMs: Long, lastShownMs: Long?): Boolean {
    val restMs = if (thresholdMinutes <= DEMO_THRESHOLD_MINUTES) 60_000L else 5 * 60_000L
    return continuousMs >= thresholdMinutes * 60_000L && (lastShownMs == null || nowMs - lastShownMs >= restMs)
}

/** Shows the snake above the current app for about eight seconds. Tapping it closes it. */
class SnakeOverlay(private val service: AccessibilityService) {
    private companion object {
        const val INVITE_MS = 6_000L
    }

    private val windows = service.getSystemService(WindowManager::class.java)
    private var view: View? = null

    fun show() {
        if (view != null) return
        val snake = SnakeView(service, onDone = ::invite)
        snake.setOnClickListener { hide() }
        snake.contentDescription = service.getString(R.string.overlay_description)
        // Only as tall as the ring: touches above and below still reach the app underneath.
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            (service.resources.displayMetrics.widthPixels * 0.9f).toInt(),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.CENTER }
        windows.addView(snake, params)
        view = snake
    }

    /** After the snake has curled up (not when it was tapped away): offer the focus game. */
    private fun invite() {
        hide()
        val card = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 32, 48, 32)
            background = GradientDrawable().apply {
                setColor(Color.argb(235, 0, 0, 0))
                cornerRadius = 48f
            }
        }
        card.addView(TextView(service).apply {
            text = service.getString(R.string.game_invite)
            setTextColor(Color.WHITE)
            textSize = 18f
        })
        card.addView(Button(service).apply {
            text = service.getString(R.string.game_play)
            setOnClickListener {
                hide()
                service.startActivity(
                    Intent(service, GameActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        })
        card.addView(Button(service).apply {
            text = service.getString(R.string.game_later)
            setOnClickListener { hide() }
        })
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.CENTER }
        windows.addView(card, params)
        view = card
        // Ignored invitations leave on their own.
        card.postDelayed({ if (view === card) hide() }, INVITE_MS)
    }

    fun hide() {
        view?.let { windows.removeView(it) }
        view = null
    }
}

/**
 * Walks in from the left, curls into a ring, bites its tail, then fades.
 * The art is one straight snake (tail left, head right) bent along the path as a mesh.
 */
private class SnakeView(context: Context, private val onDone: () -> Unit) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val snake = BitmapFactory.decodeResource(resources, R.drawable.snake_strip)
    private val mesh = FloatArray((COLUMNS + 1) * 2 * 2)
    private var progress = 0f
    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 8_000
        interpolator = LinearInterpolator()
        addUpdateListener {
            val before = progress
            progress = it.animatedValue as Float
            if (before < BITE && progress >= BITE) {
                Sounds.play(R.raw.snake_bite)
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            }
            invalidate()
        }
        addListener(object : AnimatorListenerAdapter() {
            private var cancelled = false
            override fun onAnimationCancel(animation: Animator) { cancelled = true }
            override fun onAnimationEnd(animation: Animator) { if (!cancelled) post(onDone) }
        })
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        animator.start()
        Sounds.play(R.raw.snake_in)
    }

    override fun onDetachedFromWindow() {
        animator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val ring = min(width, height) * 0.4f
        val fade = ((progress - 0.85f) / 0.15f).coerceIn(0f, 1f)
        canvas.scale(1f - 0.4f * fade, 1f - 0.4f * fade, cx, cy)
        val alpha = (255 * (1f - fade)).toInt()

        paint.textAlign = Paint.Align.CENTER
        paint.color = Color.argb(alpha * 9 / 10, 0, 0, 0)
        canvas.drawCircle(cx, cy, ring * 1.2f, paint)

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

        paint.color = Color.argb(alpha, 255, 255, 255)
        paint.textSize = ring * 0.22f
        canvas.drawText(context.getString(R.string.overlay_line1), cx, cy - ring * 0.05f, paint)
        canvas.drawText(context.getString(R.string.overlay_line2), cx, cy + ring * 0.25f, paint)
        paint.color = Color.argb(alpha * 3 / 4, 255, 255, 255)
        paint.textSize = ring * 0.14f
        canvas.drawText(context.getString(R.string.overlay_close), cx, cy + ring * 0.55f, paint)
    }

    private companion object {
        const val COLUMNS = 120

        // The moment, out of 1, when the snake reaches its own tail.
        const val BITE = 0.7f

        // Where things are in snake_strip: the snout and the part of the tail held in the mouth, as
        // shares of its length, and the line that follows the path, as a share of its height.
        const val SNOUT = 0.9825f
        const val TAIL_IN_MOUTH = 0.02f
        const val SPINE = 75f / 205f
    }
}
