package com.ouroboros.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShouldShowSnakeTest {
    private val minute = 60_000L

    @Test
    fun appearsOnceContinuousScrollingReachesTheThreshold() {
        assertFalse(shouldShowSnake(60 * minute - 1, 60, nowMs = 0, lastShownMs = null))
        assertTrue(shouldShowSnake(60 * minute, 60, nowMs = 0, lastShownMs = null))
    }

    @Test
    fun restsFiveMinutesBeforeReappearing() {
        assertFalse(shouldShowSnake(70 * minute, 60, nowMs = 5 * minute - 1, lastShownMs = 0))
        assertTrue(shouldShowSnake(70 * minute, 60, nowMs = 5 * minute, lastShownMs = 0))
    }

    @Test
    fun demoModeRestsOnlyOneMinute() {
        assertFalse(shouldShowSnake(2 * minute, DEMO_THRESHOLD_MINUTES, nowMs = minute - 1, lastShownMs = 0))
        assertTrue(shouldShowSnake(2 * minute, DEMO_THRESHOLD_MINUTES, nowMs = minute, lastShownMs = 0))
    }
}
