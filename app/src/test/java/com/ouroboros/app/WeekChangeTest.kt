package com.ouroboros.app

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WeekChangeTest {
    private val today = LocalDate.of(2026, 12, 27)
    private fun row(ago: Long, seconds: Int) = ScrollMinute(today.minusDays(ago).toString(), "a", seconds)

    @Test
    fun comparesTheLastSevenDaysWithTheSevenBefore() {
        assertEquals(-20, weekChange(listOf(row(7, 600), row(13, 400), row(0, 500), row(6, 300)), today))
        assertEquals(50, weekChange(listOf(row(8, 100), row(1, 150)), today))
    }

    @Test
    fun hasNothingToSayWithoutAnEarlierWeek() {
        assertNull(weekChange(listOf(row(0, 500), row(14, 900)), today))
    }
}
