package com.ouroboros.app

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.time.LocalDate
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

const val DEFAULT_WORK_KEYWORDS = "งาน, ประชุม, ด่วน, meeting, deadline, urgent"

private fun scoreKey(date: String) = intPreferencesKey("score_$date")

fun bestScore(context: Context, date: String): Flow<Int> =
    context.settings.data.map { it[scoreKey(date)] ?: 0 }

/** Best score of each of [days], 0 where the game was not played. */
fun bestScores(context: Context, days: List<LocalDate>): Flow<List<Pair<LocalDate, Int>>> =
    context.settings.data.map { saved -> days.map { it to (saved[scoreKey(it.toString())] ?: 0) } }

/** Removes scores and notification counts. The user's choices stay. */
suspend fun clearHistory(context: Context) {
    context.settings.edit { saved ->
        saved.asMap().keys
            .filter { it.name.startsWith("score_") || it.name.startsWith("notif_") }
            .forEach { saved.remove(it) }
    }
}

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

// A new key on purpose: whoever had snoozing on has not agreed to removal.
private val HIDE_REELS = booleanPreferencesKey("hide_reels")

fun hideReels(context: Context): Flow<Boolean> = context.settings.data.map { it[HIDE_REELS] ?: false }

suspend fun setHideReels(context: Context, on: Boolean) {
    context.settings.edit { it[HIDE_REELS] = on }
}
