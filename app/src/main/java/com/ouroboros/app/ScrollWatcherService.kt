package com.ouroboros.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager

/** Watched packages and event types live in res/xml/scroll_watcher_service.xml. */
class ScrollWatcherService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        // Never log event text: it can contain the user's messages.
        Log.d(
            TAG,
            "${event.packageName} ${AccessibilityEvent.eventTypeToString(event.eventType)} " +
                "class=${event.className} viewId=${event.source?.viewIdResourceName}",
        )
    }

    override fun onInterrupt() = Unit

    private companion object {
        const val TAG = "ScrollWatcher"
    }
}

fun isWatcherEnabled(context: Context): Boolean =
    context.getSystemService(AccessibilityManager::class.java)
        .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        .any { it.resolveInfo.serviceInfo.packageName == context.packageName }
