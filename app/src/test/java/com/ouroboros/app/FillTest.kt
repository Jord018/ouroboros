package com.ouroboros.app

import org.junit.Assert.assertEquals
import org.junit.Test

class FillTest {
    @Test
    fun zero() {
        assertEquals(0f, fillFraction(0, 60), 0f)
    }

    @Test
    fun half() {
        assertEquals(0.5f, fillFraction(30 * 60, 60), 0.0001f)
    }

    @Test
    fun exact() {
        assertEquals(1f, fillFraction(60 * 60, 60), 0f)
    }

    @Test
    fun overIsClamped() {
        assertEquals(1f, fillFraction(200 * 60, 60), 0f)
    }
}
