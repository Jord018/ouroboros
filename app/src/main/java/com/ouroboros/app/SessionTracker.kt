package com.ouroboros.app

/** Longest pause that still counts as continuous scrolling. A long Reel left 28 s between swipes. */
const val SCROLL_GAP_MS = 45_000L

/** Turns scrolling and watching into time. Time is counted between calls, never per call. */
class SessionTracker {
    private var sessionStart = 0L
    private var lastScroll: Long? = null
    private val pendingMs = mutableMapOf<String, Long>()

    /** Call on every scroll, and regularly while a clip plays. Returns how long this has gone on without a break. */
    fun onScroll(app: String, nowMs: Long, chat: Boolean): Long {
        if (chat) {
            lastScroll = null
            return 0
        }
        val last = lastScroll
        if (last == null || nowMs - last > SCROLL_GAP_MS) {
            sessionStart = nowMs
        } else {
            pendingMs.merge(app, nowMs - last, Long::plus)
        }
        lastScroll = nowMs
        return nowMs - sessionStart
    }

    /** False once the pause has been long enough that the next scroll starts a new session. */
    fun isRunning(nowMs: Long): Boolean = lastScroll.let { it != null && nowMs - it <= SCROLL_GAP_MS }

    /** Drops time not yet saved and starts over. */
    fun forget() {
        pendingMs.clear()
        lastScroll = null
    }

    fun pendingTotalMs(): Long = pendingMs.values.sum()

    /** Whole seconds not yet saved, per app. The sub-second rest stays for next time. */
    fun drain(): Map<String, Int> {
        val seconds = pendingMs.filterValues { it >= 1000 }.mapValues { (it.value / 1000).toInt() }
        seconds.keys.forEach { pendingMs[it] = pendingMs.getValue(it) % 1000 }
        return seconds
    }
}
