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

private val NEVER_REMOVED_CATEGORIES = setOf(
    Notification.CATEGORY_CALL, Notification.CATEGORY_MISSED_CALL, Notification.CATEGORY_ALARM,
    Notification.CATEGORY_SYSTEM, Notification.CATEGORY_REMINDER,
)
private const val NEVER_REMOVED_FLAGS = Notification.FLAG_ONGOING_EVENT or
    Notification.FLAG_FOREGROUND_SERVICE or Notification.FLAG_INSISTENT

// A friend passing on a reel: the app's "sent a reel" notice or a pasted link, not any talk about reels.
private val REEL_SHARE = Regex(
    """(sent|shared|ส่ง|แชร์)[^\n]{0,40}(reels?|รีล)|instagram\.com/(reels?|share/reel)/|facebook\.com/(reel|share/r)/""",
    RegexOption.IGNORE_CASE,
)

// Instagram's own words for a shared reel, and nothing else on the line. The Thai one was read on the demo phone.
private val REEL_NOTICE = Regex("""ส่งคลิป Reels ของ [@A-Za-z0-9._]+|sent a reel by [@A-Za-z0-9._]+""", RegexOption.IGNORE_CASE)

/** Written by the app, not by a person, so the model has nothing to judge; it took some of these for work. */
private fun isReelNotice(text: String): Boolean = REEL_NOTICE.matches(text.trim())

/** Hiding cannot be undone, so it takes more than counting as play does. At this share no work message of our 1000 went. */
private const val HIDE_BELOW = 0.02

/**
 * May this notification be removed? It does not come back. Only play the model is very sure of, or a shared
 * reel, in a chat or social app. Work, work words, unsure, urgent and system notices stay.
 */
fun canRemove(
    ai: Result, app: String, names: List<String>, text: String, keywords: String,
    category: String?, flags: Int, fullScreen: Boolean,
): Boolean =
    (ai.source == Source.MODEL && ai.workProbability <= HIDE_BELOW ||
        isReelNotice(text) ||
        REEL_SHARE.containsMatchIn(text) && !(ai.source == Source.MODEL && ai.label == Label.WORK)) &&
        app in CHAT_AND_SOCIAL_APPS && app !in WORK_APPS &&
        !isWorkNotification(app, names.joinToString("\n"), text, keywords) &&
        category !in NEVER_REMOVED_CATEGORIES && flags and NEVER_REMOVED_FLAGS == 0 && !fullScreen

/**
 * How a notification is counted. The on-device model decides; when it was not confident, the app's own
 * rule (work apps and a few work words) can still claim it as work. What is left stays UNSURE.
 * A shared reel is always play.
 */
fun countedAs(ai: Result, app: String, title: String, text: String, keywords: String): Label =
    when {
        isReelNotice(text) -> Label.FUN
        ai.source == Source.FALLBACK && isWorkNotification(app, title, text, keywords) -> Label.WORK
        else -> ai.label
    }

/** Work when it comes from a work app, or its title or text mentions one of the [keywords]. */
fun isWorkNotification(app: String, title: String?, text: String?, keywords: String): Boolean {
    if (app in WORK_APPS) return true
    val seen = "${title.orEmpty()}\n${text.orEmpty()}"
    return keywords.split(',').map { it.trim() }.any { it.isNotEmpty() && seen.contains(it, ignoreCase = true) }
}
