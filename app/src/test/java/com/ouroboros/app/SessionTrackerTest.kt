package com.ouroboros.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionTrackerTest {
    private val tracker = SessionTracker()

    @Test
    fun singleEventCountsNothing() {
        assertEquals(0L, tracker.onScroll("ig", 1_000, chat = false))
        assertEquals(emptyMap<String, Int>(), tracker.drain())
    }

    @Test
    fun scrollingWithinTheGapAccumulatesTime() {
        tracker.onScroll("ig", 0, chat = false)
        tracker.onScroll("ig", 15_000, chat = false)
        assertEquals(35_000L, tracker.onScroll("ig", 35_000, chat = false))
        assertEquals(mapOf("ig" to 35), tracker.drain())
    }

    @Test
    fun watchingALongReelDoesNotBreakTheSession() {
        // Seen on the demo phone: 28 s between two swipes while one clip played.
        tracker.onScroll("ig", 0, chat = false)
        assertEquals(28_000L, tracker.onScroll("ig", 28_000, chat = false))
    }

    @Test
    fun watchingOneClipAfterASingleSwipeReachesAMinute() {
        for (second in 0L..59L) tracker.onScroll("ig", second * 1_000, chat = false)
        assertEquals(60_000L, tracker.onScroll("ig", 60_000, chat = false))
        assertEquals(mapOf("ig" to 60), tracker.drain())
    }

    @Test
    fun runsUntilALongPauseOrAChat() {
        assertFalse(tracker.isRunning(0))
        tracker.onScroll("ig", 0, chat = false)
        assertTrue(tracker.isRunning(SCROLL_GAP_MS))
        assertFalse(tracker.isRunning(SCROLL_GAP_MS + 1))
        tracker.onScroll("ig", 1_000, chat = true)
        assertFalse(tracker.isRunning(1_000))
    }

    @Test
    fun longPauseStartsANewSession() {
        tracker.onScroll("ig", 0, chat = false)
        tracker.onScroll("ig", 10_000, chat = false)
        assertEquals(0L, tracker.onScroll("ig", 60_000, chat = false))
        assertEquals(mapOf("ig" to 10), tracker.drain())
    }

    @Test
    fun chatScrollEndsTheSessionAndCountsNothing() {
        tracker.onScroll("ig", 0, chat = false)
        assertEquals(0L, tracker.onScroll("ig", 5_000, chat = true))
        assertEquals(0L, tracker.onScroll("ig", 10_000, chat = false))
        assertEquals(emptyMap<String, Int>(), tracker.drain())
    }

    @Test
    fun drainKeepsTheSubSecondRemainderAndSplitsByApp() {
        tracker.onScroll("ig", 0, chat = false)
        tracker.onScroll("ig", 1_500, chat = false)
        assertEquals(mapOf("ig" to 1), tracker.drain())
        tracker.onScroll("ig", 2_000, chat = false)
        tracker.onScroll("x", 4_000, chat = false)
        assertEquals(mapOf("ig" to 1, "x" to 2), tracker.drain())
    }
}
