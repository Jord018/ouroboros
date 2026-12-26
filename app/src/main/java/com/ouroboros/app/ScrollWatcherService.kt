package com.ouroboros.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.res.Configuration
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Watched packages and event types live in res/xml/scroll_watcher_service.xml. */
class ScrollWatcherService : AccessibilityService() {

    private val tracker = SessionTracker()
    private val handler = Handler(Looper.getMainLooper())
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val saveAfterPause = Runnable { save() }
    private val watchClip = Runnable { countWatching() }
    private var feedApp = ""
    private val snake by lazy { SnakeOverlay(this) }
    private var lastShownMs: Long? = null
    private var warning = 0
    private var orientation = Configuration.ORIENTATION_UNDEFINED
    private var nudged = 0
    private var thresholdWatch: Job? = null

    @Volatile
    private var thresholdMinutes = DEFAULT_THRESHOLD_MINUTES
    private var pickedSkin: Skin? = null

    override fun onServiceConnected() {
        running = this
        orientation = resources.configuration.orientation
        Sounds.load(this, R.raw.snake_in, R.raw.snake_bite)
        thresholdWatch?.cancel()
        thresholdWatch = io.launch {
            launch { snakeSkin(this@ScrollWatcherService).collect { pickedSkin = it } }
            thresholdMinutes(this@ScrollWatcherService).collect { thresholdMinutes = it }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val app = event.packageName?.toString() ?: return
        val className = event.className?.toString()
        val viewId = event.source?.viewIdResourceName
        // Never log event text: it can contain the user's messages.
        Log.d(TAG, "$app ${AccessibilityEvent.eventTypeToString(event.eventType)} class=$className viewId=$viewId")
        if (event.eventType != AccessibilityEvent.TYPE_VIEW_SCROLLED) return

        feedApp = app
        count(isChatScreen(app, className, viewId))
        watchAgainSoon()
    }

    /** A clip that just plays sends no events, so look every second whether the user is still there. */
    private fun countWatching() {
        // Its "Leave the app" button makes no sense on the home screen or over another app.
        if (hasLeftFeed(rootInActiveWindow?.packageName?.toString(), feedApp, packageName)) snake.hide()
        if (isWatching()) count(chat = false)
        watchAgainSoon()
    }

    private fun watchAgainSoon() {
        handler.removeCallbacks(watchClip)
        if (tracker.isRunning(SystemClock.elapsedRealtime())) handler.postDelayed(watchClip, WATCH_EVERY_MS)
    }

    /** The feed app is in front, the screen is on, and nobody is typing (a chat or a comment). Reads no text. */
    private fun isWatching(): Boolean =
        getSystemService(PowerManager::class.java).isInteractive &&
            rootInActiveWindow?.packageName?.toString() == feedApp &&
            findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.isEditable != true

    private fun count(chat: Boolean) {
        // elapsedRealtime keeps running while the phone sleeps, so a nap reads as a long pause.
        val now = SystemClock.elapsedRealtime()
        val continuousMs = tracker.onScroll(feedApp, now, chat)
        Log.d(TAG, "continuous=${continuousMs / 1000}s")
        snake.skin = pickedSkin ?: skinFor(feedApp)
        if (shouldShowSnake(continuousMs, thresholdMinutes, now, lastShownMs)) {
            warning = nextWarning(warning, continuousMs, now, lastShownMs)
            lastShownMs = now
            snake.show(warning, (continuousMs / 60_000).toInt())
        }

        val due = nudgesDue(continuousMs, thresholdMinutes)
        if (due > nudged) snake.nudge(due - 1)
        nudged = due

        handler.removeCallbacks(saveAfterPause)
        handler.postDelayed(saveAfterPause, SCROLL_GAP_MS)
        if (tracker.pendingTotalMs() >= SAVE_EVERY_MS) save()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (newConfig.orientation == orientation) return
        orientation = newConfig.orientation
        snake.onTurned()
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        running = null
        handler.removeCallbacks(watchClip)
        handler.removeCallbacks(saveAfterPause)
        thresholdWatch?.cancel()
        snake.hide()
        save()
        super.onDestroy()
    }

    private fun save() {
        val seconds = tracker.drain()
        if (seconds.isEmpty()) return
        // ponytail: dated at save time, so up to a minute before midnight lands on the next day.
        val date = LocalDate.now().toString()
        val dao = ScrollDatabase.get(this).dao()
        io.launch { seconds.forEach { (app, s) -> dao.add(date, app, s) } }
    }

    companion object {
        private var running: ScrollWatcherService? = null

        /**
         * Turns our own accessibility service off, because banking apps refuse to open while it is on.
         * Only the user can turn it back on, in system Settings.
         */
        fun pause() {
            running?.disableSelf()
        }

        /** So that deleted history does not come back with the next save. */
        fun forgetUnsaved() {
            running?.tracker?.forget()
        }

        private const val TAG = "ScrollWatcher"
        private const val SAVE_EVERY_MS = 60_000L
        private const val WATCH_EVERY_MS = 1_000L
    }
}

/** [front] is null while windows change, and our [own] package when a screen reader is on the snake itself. */
fun hasLeftFeed(front: String?, feedApp: String, own: String): Boolean = front != null && front != feedApp && front != own

fun isWatcherEnabled(context: Context): Boolean =
    context.getSystemService(AccessibilityManager::class.java)
        .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        .any { it.resolveInfo.serviceInfo.packageName == context.packageName }
