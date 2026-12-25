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
import kotlinx.coroutines.flow.first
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
 * switches it on, snoozes play messages. Never cancels one, and never logs or stores a title or text.
 */
class NotificationCounter : NotificationListenerService() {
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val seen = SeenMessages()
    private var watching: Job? = null

    @Volatile private var snooze = Snooze()

    // Null until loaded: nothing is snoozed before the user's own keywords are known.
    @Volatile private var keywords: String? = null

    override fun onListenerConnected() {
        watching?.cancel()
        watching = io.launch {
            launch { workKeywords(this@NotificationCounter).collect { keywords = it } }
            launch { snooze(this@NotificationCounter).collect { snooze = it } }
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
        // Also stops a snoozed message that comes back from being counted or snoozed again.
        if (!seen.isNew(sbn.key, extras, notification.`when`)) return

        val words = keywords
        val names = listOfNotNull(title, extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
        if (snooze.on && words != null && canSnooze(
                ai, sbn.packageName, names, text, words,
                notification.category, notification.flags, notification.fullScreenIntent != null,
            )
        ) {
            snoozeNotification(sbn.key, snooze.minutes * 60_000L)
        }
        io.launch {
            val work = countsAsWork(ai, sbn.packageName, title, text, workKeywords(this@NotificationCounter).first())
            countNotification(this@NotificationCounter, LocalDate.now().toString(), work)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification, rankingMap: RankingMap?, reason: Int) {
        // A snoozed message is still around: remember it, or its return would start the cycle again.
        if (reason != REASON_SNOOZED) seen.forget(sbn.key)
    }
}

fun isNotificationAccessOn(context: Context): Boolean {
    val ours = ComponentName(context, NotificationCounter::class.java)
    return Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        .orEmpty().split(':').any { ComponentName.unflattenFromString(it) == ours }
}
