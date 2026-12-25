package com.ouroboros.app

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settings by preferencesDataStore("settings")
private val THRESHOLD_MINUTES = intPreferencesKey("threshold_minutes")

const val DEFAULT_THRESHOLD_MINUTES = 60
const val DEMO_THRESHOLD_MINUTES = 1

fun thresholdMinutes(context: Context): Flow<Int> =
    context.settings.data.map { it[THRESHOLD_MINUTES] ?: DEFAULT_THRESHOLD_MINUTES }

suspend fun setThresholdMinutes(context: Context, minutes: Int) {
    context.settings.edit { it[THRESHOLD_MINUTES] = minutes }
}

private val WORK_KEYWORDS = stringPreferencesKey("work_keywords")
const val DEFAULT_WORK_KEYWORDS = "งาน, ประชุม, ด่วน, meeting, deadline, urgent"

fun workKeywords(context: Context): Flow<String> =
    context.settings.data.map { it[WORK_KEYWORDS] ?: DEFAULT_WORK_KEYWORDS }

suspend fun setWorkKeywords(context: Context, keywords: String) {
    context.settings.edit { it[WORK_KEYWORDS] = keywords }
}

private fun scoreKey(date: String) = intPreferencesKey("score_$date")

fun bestScore(context: Context, date: String): Flow<Int> =
    context.settings.data.map { it[scoreKey(date)] ?: 0 }

suspend fun saveScore(context: Context, date: String, score: Int) {
    context.settings.edit { it[scoreKey(date)] = maxOf(score, it[scoreKey(date)] ?: 0) }
}

private fun countKey(date: String, work: Boolean) = intPreferencesKey("notif_${if (work) "work" else "other"}_$date")

/** Work and other notification counts for one day. Counts only, never their content. */
fun notificationCounts(context: Context, date: String): Flow<Pair<Int, Int>> =
    context.settings.data.map { (it[countKey(date, true)] ?: 0) to (it[countKey(date, false)] ?: 0) }

suspend fun countNotification(context: Context, date: String, work: Boolean) {
    context.settings.edit { it[countKey(date, work)] = (it[countKey(date, work)] ?: 0) + 1 }
}
