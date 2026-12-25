package com.ouroboros.app

import java.time.LocalDate

/** 0 (fresh) to 4 (worn out): today's scrolling as a share of the threshold: 25, 50, 100, 150 %. */
fun doomLevel(todaySeconds: Int, thresholdMinutes: Int): Int {
    val percent = todaySeconds * 100L / (thresholdMinutes * 60L)
    return listOf(25, 50, 100, 150).count { percent >= it }
}

/** Total seconds for each of the seven days ending [today], oldest first. */
fun lastSevenDays(rows: List<ScrollMinute>, today: LocalDate): List<Pair<LocalDate, Int>> =
    (6L downTo 0L).map { ago ->
        val day = today.minusDays(ago)
        day to rows.filter { it.date == day.toString() }.sumOf { it.seconds }
    }
