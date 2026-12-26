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
    fun sampleDaysShowEveryLevelAndLeaveTodayAlone() {
        val today = LocalDate.parse("2026-12-26")
        val week = withSampleDays(lastSevenDays(listOf(ScrollMinute("2026-12-26", "ig", 7)), today))
        assertEquals(setOf(0, 1, 2, 3, 4), week.dropLast(1).map { doomLevel(it.second, DEFAULT_THRESHOLD_MINUTES) }.toSet())
        assertEquals(today to 7, week.last())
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

    @Test
    fun levelStartIsWhereTheLevelBegins() {
        for (minutes in listOf(30, 60, 90, 120)) for (level in 1..4) {
            val start = levelStart(level, minutes * 60)
            assertEquals(level, doomLevel(start, minutes))
            assertEquals(level - 1, doomLevel(start - 1, minutes))
        }
    }

    @Test
    fun averageLeavesOutDaysBeforeTheFirstScroll() {
        val day = LocalDate.of(2026, 12, 26)
        assertEquals(150, dailyAverage(listOf(0, 0, 0, 0, 0, 180, 120).map { day to it }))
        assertEquals(0, dailyAverage(List(7) { day to 0 }))
    }
}
