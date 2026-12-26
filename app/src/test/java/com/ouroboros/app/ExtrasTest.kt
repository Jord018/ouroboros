package com.ouroboros.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import notifai.Label
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExtrasTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun csvHasAHeaderAndOneLinePerRow() {
        assertEquals(
            "date,app,seconds\n2026-12-25,com.instagram.android,90\n",
            toCsv(listOf(ScrollMinute("2026-12-25", "com.instagram.android", 90))),
        )
    }

    @Test
    fun workAppsAndKeywordsMarkANotificationAsWork() {
        val words = "boss, Deadline"
        assertTrue(isWorkNotification("com.Slack", "anyone", "lunch?", words))
        assertTrue(isWorkNotification("jp.naver.line.android", "Boss", "call me", words))
        assertTrue(isWorkNotification("jp.naver.line.android", "Ann", "the deadline moved", words))
        assertFalse(isWorkNotification("jp.naver.line.android", "Ann", "lunch?", words))
        assertFalse(isWorkNotification("com.instagram.android", null, null, " , "))
    }

    @Test
    fun eachKindOfNotificationIsCountedOnItsOwn() = runBlocking {
        countNotification(context, "2026-12-27", Label.UNSURE)
        countNotification(context, "2026-12-27", Label.UNSURE)
        countNotification(context, "2026-12-27", Label.WORK)
        assertEquals(
            mapOf(Label.WORK to 1, Label.FUN to 0, Label.UNSURE to 2),
            notificationCounts(context, "2026-12-27").first(),
        )
    }

    @Test
    fun onlyTheBestScoreOfADayIsKept() = runBlocking {
        saveScore(context, "2026-12-25", 7)
        saveScore(context, "2026-12-25", 3)
        assertEquals(7, bestScore(context, "2026-12-25").first())
        assertEquals(0, bestScore(context, "2026-12-26").first())
    }
}
