package com.ouroboros.app

import android.app.Notification
import notifai.Label
import notifai.Result
import notifai.Source
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CanRemoveTest {
    private val fun_ = Result(Label.FUN, 0.01, Source.MODEL)

    private fun can(
        ai: Result = fun_,
        app: String = "com.discord",
        names: List<String> = listOf("Ann"),
        text: String = "Ann sent a reel by cat.daily",
        category: String? = Notification.CATEGORY_MESSAGE,
        flags: Int = 0,
        fullScreen: Boolean = false,
    ) = canRemove(ai, app, names, text, "boss, โปรเจกต์", category, flags, fullScreen)

    @Test
    fun aReelFromAFriendIsRemoved() {
        assertTrue(can())
        assertTrue(can(category = null))
        assertTrue(can(text = "ส่ง Reel ของ cat.daily"))
        assertTrue(can(text = "ส่งรีลให้คุณ"))
        assertTrue(can(text = "ดูนี่ https://www.instagram.com/reel/abc123/"))
        assertTrue(can(text = "https://www.facebook.com/share/r/abc123/"))
        assertTrue(can(ai = Result(Label.UNSURE, 0.5, Source.FALLBACK)))
    }

    @Test
    fun instagramsOwnReelNoticeGoesEvenWhenTheModelSaysWork() {
        val work = Result(Label.WORK, 0.84, Source.MODEL)
        assertTrue(can(ai = work, app = "com.instagram.android", text = "ส่งคลิป Reels ของ cat.daily_01"))
        assertTrue(can(ai = work, app = "com.instagram.android", text = "sent a reel by cat.daily_01"))
        // Typed by a person: the model's word counts.
        assertFalse(can(ai = work, text = "ส่ง reel โปรโมทให้ลูกค้าดูหน่อย"))
        assertFalse(can(ai = work, text = "ส่งคลิป Reels ของ cat.daily ให้ลูกค้าด้วย"))
        assertFalse(can(ai = work, names = listOf("กลุ่มโปรเจกต์"), text = "ส่งคลิป Reels ของ cat.daily"))
    }

    @Test
    fun onlyPlayTheModelIsVerySureOfIsRemoved() {
        assertTrue(can(text = "เล่นเกมกัน"))
        assertFalse(can(ai = Result(Label.FUN, 0.1, Source.MODEL), text = "เล่นเกมกัน"))
        assertFalse(can(ai = Result(Label.FUN, 0.01, Source.FALLBACK), text = "เล่นเกมกัน"))
        assertFalse(can(text = "boss เล่นเกมกัน"))
        assertFalse(can(app = "com.Slack", text = "เล่นเกมกัน"))
    }

    @Test
    fun otherMessagesAndSureWorkAreKept() {
        val unsure = Result(Label.UNSURE, 0.5, Source.FALLBACK)
        assertFalse(can(ai = unsure, text = "ตัดต่อ reel ให้เสร็จก่อนบ่าย"))
        assertFalse(can(ai = unsure, text = "https://www.instagram.com/p/abc123/"))
        assertFalse(can(ai = Result(Label.WORK, 0.99, Source.MODEL)))
    }

    @Test
    fun workKeywordsInTextOrAnyNameAndWorkAppsAreNeverRemoved() {
        assertFalse(can(text = "boss sent a reel"))
        assertFalse(can(names = listOf("Ann", "กลุ่มโปรเจกต์")))
        assertFalse(can(app = "com.Slack"))
        assertFalse(can(app = "com.google.android.gm"))
    }

    @Test
    fun systemAppsCallsAlarmsAndOngoingAreNeverRemoved() {
        assertFalse(can(app = "com.android.deskclock"))
        assertFalse(can(app = "com.android.systemui"))
        assertFalse(can(category = Notification.CATEGORY_CALL))
        assertFalse(can(category = Notification.CATEGORY_MISSED_CALL))
        assertFalse(can(category = Notification.CATEGORY_ALARM))
        assertFalse(can(category = Notification.CATEGORY_SYSTEM))
        assertFalse(can(flags = Notification.FLAG_ONGOING_EVENT))
        assertFalse(can(flags = Notification.FLAG_FOREGROUND_SERVICE))
        assertFalse(can(flags = Notification.FLAG_INSISTENT))
        assertFalse(can(fullScreen = true))
    }
}
