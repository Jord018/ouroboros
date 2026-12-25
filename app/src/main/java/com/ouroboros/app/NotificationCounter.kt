package com.ouroboros.app

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Optional, off until the user grants notification access. Only reads: it never cancels, snoozes or
 * changes a notification, and never logs or stores a title or text.
 */
class NotificationCounter : NotificationListenerService() {
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // ponytail: in memory, so a service restart can count a still-visible notification again.
    private val showing = mutableSetOf<String>()

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val flags = sbn.notification.flags
        if (sbn.isOngoing || flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        if (sbn.packageName == packageName || !showing.add(sbn.key)) return
        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        io.launch {
            val work = isWorkNotification(sbn.packageName, title, text, workKeywords(this@NotificationCounter).first())
            countNotification(this@NotificationCounter, LocalDate.now().toString(), work)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        showing.remove(sbn.key)
    }
}

fun isNotificationAccessOn(context: Context): Boolean {
    val ours = ComponentName(context, NotificationCounter::class.java)
    return Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        .orEmpty().split(':').any { ComponentName.unflattenFromString(it) == ours }
}
