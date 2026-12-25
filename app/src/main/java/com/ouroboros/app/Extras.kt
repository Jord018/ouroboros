package com.ouroboros.app

/** Daily scroll time for comparing before and after. Nothing but date, app package and seconds. */
fun toCsv(rows: List<ScrollMinute>): String =
    "date,app,seconds\n" + rows.joinToString("") { "${it.date},${it.app},${it.seconds}\n" }

private val WORK_APPS = setOf(
    "com.Slack", "com.microsoft.teams", "com.google.android.gm", "com.google.android.apps.dynamite",
    "com.microsoft.office.outlook", "com.atlassian.android.jira.core", "com.linecorp.works.android",
)

/** Work when it comes from a work app, or its title or text mentions one of the user's [keywords]. */
fun isWorkNotification(app: String, title: String?, text: String?, keywords: String): Boolean {
    if (app in WORK_APPS) return true
    val seen = "${title.orEmpty()}\n${text.orEmpty()}"
    return keywords.split(',').map { it.trim() }.any { it.isNotEmpty() && seen.contains(it, ignoreCase = true) }
}
