package com.ouroboros.app

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import notifai.NotificationAi

/**
 * Tells a new message from a repost. Chat apps reuse one notification per chat, so the key is not
 * enough. Keeps only a hash per key, in memory.
 * ponytail: a service restart forgets, and a still-visible message can then count once more.
 */
class SeenMessages {
    private val last = mutableMapOf<String, Int>()

    fun isNew(key: String, extras: Bundle, postedWhen: Long): Boolean {
        @Suppress("DEPRECATION")
        val message = extras.getParcelableArray(Notification.EXTRA_MESSAGES)?.lastOrNull() as? Bundle
        // A chat message carries its own time; anything else only the notification's.
        val id = if (message != null) {
            listOf(message.getCharSequence("text")?.toString(), message.getLong("time")).hashCode()
        } else {
            listOf(NotificationAi.readText(extras), postedWhen).hashCode()
        }
        return last.put(key, id) != id
    }

    fun forget(key: String) {
        last.remove(key)
    }
}

/**
 * Optional, off until the user grants notification access. Reads, counts and, only when the user
 * switches it on, removes reel notifications. Never logs or stores a title or text.
 */
class NotificationCounter : NotificationListenerService() {
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val seen = SeenMessages()
    private var watching: Job? = null

    @Volatile private var hide = false


    override fun onListenerConnected() {
        watching?.cancel()
        watching = io.launch {
            launch { hideReels(this@NotificationCounter).collect { hide = it } }
        }
    }

    override fun onDestroy() {
        watching?.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!isCountedApp(sbn.packageName)) return
        // Null for ongoing notices, group summaries, our own and ones without text.
        val ai = NotificationAi.classify(this, sbn) ?: return
        val notification = sbn.notification
        val extras = notification.extras
        val (title, text) = NotificationAi.readText(extras) ?: return
        val names = listOfNotNull(title, extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
        // Before the repost check: a reel posted again must go again.
        if (hide && canRemove(
                ai, sbn.packageName, names, text, DEFAULT_WORK_KEYWORDS,
                notification.category, notification.flags, notification.fullScreenIntent != null,
            )
        ) {
            cancelNotification(sbn.key)
        }
        if (!seen.isNew(sbn.key, extras, notification.`when`)) return
        io.launch {
            val work = countsAsWork(ai, sbn.packageName, title, text, DEFAULT_WORK_KEYWORDS)
            countNotification(this@NotificationCounter, LocalDate.now().toString(), work)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification, rankingMap: RankingMap?, reason: Int) {
        // Our own removal is not the user clearing it: a repost of that message is not a new one.
        if (reason != REASON_LISTENER_CANCEL) seen.forget(sbn.key)
    }
}

fun isNotificationAccessOn(context: Context): Boolean {
    val ours = ComponentName(context, NotificationCounter::class.java)
    return Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        .orEmpty().split(':').any { ComponentName.unflattenFromString(it) == ours }
}
