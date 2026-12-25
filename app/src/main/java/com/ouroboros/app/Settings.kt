package com.ouroboros.app

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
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
