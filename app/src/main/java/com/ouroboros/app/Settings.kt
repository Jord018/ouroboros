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
import notifai.Label

private val Context.settings by preferencesDataStore("settings")
private val THRESHOLD_MINUTES = intPreferencesKey("threshold_minutes")

const val DEFAULT_THRESHOLD_MINUTES = 60
const val DEMO_THRESHOLD_MINUTES = 1

/** The limit in seconds. Demo mode is saved as 1 minute, but its limit is 30 seconds. */
fun thresholdSeconds(minutes: Int): Int = if (minutes <= DEMO_THRESHOLD_MINUTES) 30 else minutes * 60

fun thresholdMinutes(context: Context): Flow<Int> =
    context.settings.data.map { it[THRESHOLD_MINUTES] ?: DEFAULT_THRESHOLD_MINUTES }

suspend fun setThresholdMinutes(context: Context, minutes: Int) {
    context.settings.edit { it[THRESHOLD_MINUTES] = minutes }
}

private val SNAKE_SKIN = stringPreferencesKey("snake_skin")

/** The snake the user picked, or null for the one that goes with each app. */
fun snakeSkin(context: Context): Flow<Skin?> =
    context.settings.data.map { saved -> Skin.entries.find { it.name == saved[SNAKE_SKIN] } }

suspend fun setSnakeSkin(context: Context, skin: Skin?) {
    context.settings.edit { if (skin == null) it.remove(SNAKE_SKIN) else it[SNAKE_SKIN] = skin.name }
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

private fun countKey(date: String, label: Label) = intPreferencesKey(
    when (label) {
        Label.WORK -> "notif_work_$date"
        Label.FUN -> "notif_other_$date"
        Label.UNSURE -> "notif_unsure_$date"
    },
)

/** How many notifications of each kind came in one day. Counts only, never their content. */
fun notificationCounts(context: Context, date: String): Flow<Map<Label, Int>> =
    context.settings.data.map { saved -> Label.entries.associateWith { saved[countKey(date, it)] ?: 0 } }

suspend fun countNotification(context: Context, date: String, label: Label) {
    context.settings.edit { it[countKey(date, label)] = (it[countKey(date, label)] ?: 0) + 1 }
}

// A new key on purpose: whoever had snoozing on has not agreed to removal.
private val HIDE_PLAY = booleanPreferencesKey("hide_play")

fun hidePlay(context: Context): Flow<Boolean> = context.settings.data.map { it[HIDE_PLAY] ?: false }

suspend fun setHidePlay(context: Context, on: Boolean) {
    context.settings.edit { it[HIDE_PLAY] = on }
}
