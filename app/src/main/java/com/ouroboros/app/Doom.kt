package com.ouroboros.app

import java.time.LocalDate

/** 0 (fresh) to 4 (worn out): today's scrolling as a share of the threshold: 25, 50, 100, 150 %. */
fun doomLevel(todaySeconds: Int, thresholdMinutes: Int): Int {
    val percent = todaySeconds * 100L / thresholdSeconds(thresholdMinutes)
    return listOf(25, 50, 100, 150).count { percent >= it }
}

/** Demo mode's short limit is for today only; with it, every earlier day would look worn out. */
fun limitForDay(thresholdMinutes: Int, isToday: Boolean): Int =
    if (thresholdMinutes <= DEMO_THRESHOLD_MINUTES && !isToday) DEFAULT_THRESHOLD_MINUTES else thresholdMinutes

/** [seconds] as a share of the threshold, 0f..1f. */
fun fillFraction(seconds: Int, thresholdMinutes: Int): Float =
    (seconds / thresholdSeconds(thresholdMinutes).toFloat()).coerceIn(0f, 1f)

/**
 * How the last seven days compare with the seven before, in percent. Null without an earlier week.
 * ponytail: a partly recorded earlier week reads as less scrolling; needs an install date to fix.
 */
fun weekChange(rows: List<ScrollMinute>, today: LocalDate): Int? {
    val now = lastSevenDays(rows, today).sumOf { it.second }
    val before = lastSevenDays(rows, today.minusDays(7)).sumOf { it.second }
    return if (before == 0) null else ((now - before) * 100L / before).toInt()
}

/** Total seconds for each of the seven days ending [today], oldest first. */
fun lastSevenDays(rows: List<ScrollMinute>, today: LocalDate): List<Pair<LocalDate, Int>> =
    (6L downTo 0L).map { ago ->
        val day = today.minusDays(ago)
        day to rows.filter { it.date == day.toString() }.sumOf { it.seconds }
    }
