package com.ouroboros.app

import android.app.Notification
import android.os.Bundle
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SeenMessagesTest {
    private val seen = SeenMessages()

    private fun chat(text: String, time: Long) = Bundle().apply {
        val message = Bundle().apply {
            putCharSequence("text", text)
            putLong("time", time)
        }
        putParcelableArray(Notification.EXTRA_MESSAGES, arrayOf(message))
    }

    private fun plain(text: String) = Bundle().apply { putCharSequence(Notification.EXTRA_TEXT, text) }

    @Test
    fun aNewMessageUnderTheSameKeyCounts() {
        assertTrue(seen.isNew("line", chat("hi", 1), postedWhen = 0))
        assertTrue(seen.isNew("line", chat("play?", 2), postedWhen = 0))
    }

    @Test
    fun theSameMessagePostedAgainDoesNot() {
        assertTrue(seen.isNew("line", chat("hi", 1), postedWhen = 10))
        assertFalse(seen.isNew("line", chat("hi", 1), postedWhen = 99))
        assertTrue(seen.isNew("mail", plain("hi"), postedWhen = 5))
        assertFalse(seen.isNew("mail", plain("hi"), postedWhen = 5))
    }

    @Test
    fun identicalWordsSentAgainCount() {
        assertTrue(seen.isNew("line", chat("ok", 1), postedWhen = 0))
        assertTrue(seen.isNew("line", chat("ok", 2), postedWhen = 0))
        assertTrue(seen.isNew("sms", plain("ok"), postedWhen = 1))
        assertTrue(seen.isNew("sms", plain("ok"), postedWhen = 2))
    }

    @Test
    fun aDismissedNotificationStartsOver() {
        seen.isNew("line", chat("hi", 1), postedWhen = 0)
        seen.forget("line")
        assertTrue(seen.isNew("line", chat("hi", 1), postedWhen = 0))
    }
}
