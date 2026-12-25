package com.ouroboros.app

import notifai.Label
import notifai.Result
import notifai.Source
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CountsAsWorkTest {
    private fun work(label: Label, source: Source, app: String = "jp.naver.line.android", text: String = "hello") =
        countsAsWork(Result(label, 0.5, source), app, "Ann", text, keywords = "boss, โปรเจกต์")

    @Test
    fun aConfidentModelDecidesAlone() {
        assertTrue(work(Label.WORK, Source.MODEL))
        assertFalse(work(Label.FUN, Source.MODEL, text = "boss party"))
    }

    @Test
    fun unsurePassesAsWork() {
        assertTrue(work(Label.UNSURE, Source.FALLBACK))
    }

    @Test
    fun theUsersKeywordsAndWorkAppsWinWhenTheModelIsUnsure() {
        assertTrue(work(Label.FUN, Source.FALLBACK, text = "the boss said lol"))
        assertTrue(work(Label.FUN, Source.FALLBACK, app = "com.Slack"))
        assertFalse(work(Label.FUN, Source.FALLBACK))
    }
}
