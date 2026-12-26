package com.ouroboros.app

import java.time.LocalDate

/** Where each level starts, in percent of the threshold. */
private val LevelPercent = listOf(0, 25, 50, 100, 150)

/** 0 (fresh) to 4 (worn out): today's scrolling as a share of the threshold. */
fun doomLevel(todaySeconds: Int, thresholdMinutes: Int): Int {
    val percent = todaySeconds * 100L / thresholdSeconds(thresholdMinutes)
    return LevelPercent.count { percent >= it } - 1
}

/** The first second of scrolling that counts as [level]. */
fun levelStart(level: Int, limitSeconds: Int): Int = (LevelPercent[level] * limitSeconds + 99) / 100

/** Seconds a day, from the first day with any scrolling, so days before the install do not count. */
fun dailyAverage(week: List<Pair<LocalDate, Int>>): Int =
    week.map { it.second }.dropWhile { it == 0 }.ifEmpty { listOf(0) }.average().toInt()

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

/** One day at each level, then one more, in minutes against the usual limit. */
private val SampleMinutes = listOf(10, 20, 42, 75, 100, 35)

/**
 * Demo mode: the six days before today become samples, so every snake can be seen. Today stays real.
 * Only for the Home screen: nothing is saved, shared or exported.
 */
fun withSampleDays(week: List<Pair<LocalDate, Int>>): List<Pair<LocalDate, Int>> =
    week.mapIndexed { index, day -> SampleMinutes.getOrNull(index)?.let { day.first to it * 60 } ?: day }
