package com.ouroboros.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Watched packages and event types live in res/xml/scroll_watcher_service.xml. */
class ScrollWatcherService : AccessibilityService() {

    private val tracker = SessionTracker()
    private val handler = Handler(Looper.getMainLooper())
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val saveAfterPause = Runnable { save() }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val app = event.packageName?.toString() ?: return
        val className = event.className?.toString()
        val viewId = event.source?.viewIdResourceName
        // Never log event text: it can contain the user's messages.
        Log.d(TAG, "$app ${AccessibilityEvent.eventTypeToString(event.eventType)} class=$className viewId=$viewId")
        if (event.eventType != AccessibilityEvent.TYPE_VIEW_SCROLLED) return

        // elapsedRealtime keeps running while the phone sleeps, so a nap reads as a long pause.
        val continuousMs = tracker.onScroll(app, SystemClock.elapsedRealtime(), isChatScreen(app, className, viewId))
        Log.d(TAG, "continuous=${continuousMs / 1000}s")

        handler.removeCallbacks(saveAfterPause)
        handler.postDelayed(saveAfterPause, SCROLL_GAP_MS)
        if (tracker.pendingTotalMs() >= SAVE_EVERY_MS) save()
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        handler.removeCallbacks(saveAfterPause)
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

    private companion object {
        const val TAG = "ScrollWatcher"
        const val SAVE_EVERY_MS = 60_000L
    }
}

fun isWatcherEnabled(context: Context): Boolean =
    context.getSystemService(AccessibilityManager::class.java)
        .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        .any { it.resolveInfo.serviceInfo.packageName == context.packageName }
