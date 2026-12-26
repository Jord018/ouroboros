package com.ouroboros.app

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class DoomTest {
    @Test
    fun levelRisesWithTodaysShareOfTheThreshold() {
        val minutes = listOf(0, 14, 15, 29, 30, 59, 60, 89, 90, 600)
        assertEquals(listOf(0, 0, 1, 1, 2, 2, 3, 3, 4, 4), minutes.map { doomLevel(it * 60, thresholdMinutes = 60) })
    }

    @Test
    fun demoModeJudgesOnlyTodayByItsShortLimit() {
        assertEquals(DEMO_THRESHOLD_MINUTES, limitForDay(DEMO_THRESHOLD_MINUTES, isToday = true))
        assertEquals(DEFAULT_THRESHOLD_MINUTES, limitForDay(DEMO_THRESHOLD_MINUTES, isToday = false))
        assertEquals(30, limitForDay(30, isToday = false))
    }

    @Test
    fun weekHasSevenDaysWithAppsAddedUpAndGapsAsZero() {
        val today = LocalDate.parse("2026-12-26")
        val rows = listOf(
            ScrollMinute("2026-12-19", "ig", 999), // eight days old
            ScrollMinute("2026-12-20", "ig", 10),
            ScrollMinute("2026-12-26", "ig", 60),
            ScrollMinute("2026-12-26", "fb", 30),
        )
        val week = lastSevenDays(rows, today)
        assertEquals(LocalDate.parse("2026-12-20"), week.first().first)
        assertEquals(today, week.last().first)
        assertEquals(listOf(10, 0, 0, 0, 0, 0, 90), week.map { it.second })
    }
}
