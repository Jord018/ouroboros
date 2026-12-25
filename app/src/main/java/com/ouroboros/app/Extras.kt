package com.ouroboros.app

import android.app.Notification
import notifai.Label
import notifai.Result
import notifai.Source

/** Daily scroll time for comparing before and after. Nothing but date, app package and seconds. */
fun toCsv(rows: List<ScrollMinute>): String =
    "date,app,seconds\n" + rows.joinToString("") { "${it.date},${it.app},${it.seconds}\n" }

private val WORK_APPS = setOf(
    "com.Slack", "com.microsoft.teams", "com.google.android.gm", "com.google.android.apps.dynamite",
    "com.microsoft.office.outlook", "com.atlassian.android.jira.core", "com.linecorp.works.android",
)

private val CHAT_AND_SOCIAL_APPS = setOf(
    "jp.naver.line.android", "com.discord", "com.instagram.android", "com.facebook.orca",
    "com.facebook.katana", "com.whatsapp", "org.telegram.messenger", "org.thoughtcrime.securesms",
    "com.tencent.mm", "com.viber.voip", "com.twitter.android", "com.reddit.frontpage",
    "com.snapchat.android", "com.zhiliaoapp.musically", "com.ss.android.ugc.trill",
    "com.google.android.apps.messaging",
)

/** Only chat, social and work apps are counted; system and other notices would swamp the numbers. */
fun isCountedApp(app: String): Boolean = app in CHAT_AND_SOCIAL_APPS || app in WORK_APPS

private val NEVER_SNOOZED_CATEGORIES = setOf(
    Notification.CATEGORY_CALL, Notification.CATEGORY_MISSED_CALL, Notification.CATEGORY_ALARM,
    Notification.CATEGORY_SYSTEM, Notification.CATEGORY_REMINDER,
)
private const val NEVER_SNOOZED_FLAGS = Notification.FLAG_ONGOING_EVENT or
    Notification.FLAG_FOREGROUND_SERVICE or Notification.FLAG_INSISTENT

/**
 * May this notification be put aside for a while? Only chat and social messages the model itself
 * called FUN. Anything doubtful, work-related, urgent or from the system stays.
 */
fun canSnooze(
    ai: Result, app: String, names: List<String>, text: String, keywords: String,
    category: String?, flags: Int, fullScreen: Boolean,
): Boolean =
    ai.source == Source.MODEL && ai.label == Label.FUN &&
        app in CHAT_AND_SOCIAL_APPS && app !in WORK_APPS &&
        !isWorkNotification(app, names.joinToString("\n"), text, keywords) &&
        category !in NEVER_SNOOZED_CATEGORIES && flags and NEVER_SNOOZED_FLAGS == 0 && !fullScreen

/**
 * The on-device model decides; play only when the result is FUN. When the model was not confident,
 * the app's own rule (work apps and the user's keywords) can still claim the notification as work.
 */
fun countsAsWork(ai: Result, app: String, title: String, text: String, keywords: String): Boolean =
    ai.label != Label.FUN || (ai.source == Source.FALLBACK && isWorkNotification(app, title, text, keywords))

/** Work when it comes from a work app, or its title or text mentions one of the user's [keywords]. */
fun isWorkNotification(app: String, title: String?, text: String?, keywords: String): Boolean {
    if (app in WORK_APPS) return true
    val seen = "${title.orEmpty()}\n${text.orEmpty()}"
    return keywords.split(',').map { it.trim() }.any { it.isNotEmpty() && seen.contains(it, ignoreCase = true) }
}
