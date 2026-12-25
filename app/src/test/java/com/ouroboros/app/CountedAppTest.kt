package com.ouroboros.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CountedAppTest {
    @Test
    fun chatSocialAndWorkAppsAreCounted() {
        listOf("jp.naver.line.android", "com.discord", "com.instagram.android", "com.facebook.orca", "com.Slack")
            .forEach { assertTrue(it, isCountedApp(it)) }
    }

    @Test
    fun systemAndOtherAppsAreNot() {
        listOf("android", "com.android.systemui", "com.android.vending", "com.example.bank")
            .forEach { assertFalse(it, isCountedApp(it)) }
    }
}
