package com.ouroboros.app

import org.junit.Assert.assertEquals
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

    @Test
    fun demoModeWarnsAfterThirtySeconds() {
        assertFalse(shouldShowSnake(29_999, DEMO_THRESHOLD_MINUTES, nowMs = 0, lastShownMs = null))
        assertTrue(shouldShowSnake(30_000, DEMO_THRESHOLD_MINUTES, nowMs = 0, lastShownMs = null))
        assertEquals(1, nudgesDue(15_000, DEMO_THRESHOLD_MINUTES))
        assertEquals(1, nudgesDue(29_000, DEMO_THRESHOLD_MINUTES))
        assertEquals(1f, fillFraction(30, DEMO_THRESHOLD_MINUTES), 0f)
    }

    @Test
    fun warningsGrowOnlyWithinOneScrollSession() {
        assertEquals(0, nextWarning(3, 60 * minute, nowMs = 100 * minute, lastShownMs = null))
        assertEquals(1, nextWarning(0, 65 * minute, nowMs = 100 * minute, lastShownMs = 95 * minute))
        assertEquals(0, nextWarning(1, 60 * minute, nowMs = 200 * minute, lastShownMs = 100 * minute))
    }

    @Test
    fun visitsHalfwayAndNearTheLimitButNotAfterIt() {
        assertEquals(0, nudgesDue(30 * minute - 1, 60))
        assertEquals(1, nudgesDue(30 * minute, 60))
        assertEquals(2, nudgesDue(59 * minute, 60))
        assertEquals(0, nudgesDue(60 * minute, 60))
    }

    @Test
    fun snakeLeavesWithTheFeedApp() {
        val feed = "com.instagram.android"
        val own = "com.ouroboros.app"
        assertEquals(false, hasLeftFeed(feed, feed, own))
        assertEquals(false, hasLeftFeed(null, feed, own))
        assertEquals(false, hasLeftFeed(own, feed, own))
        assertEquals(true, hasLeftFeed("com.android.launcher", feed, own))
    }
}
