package com.ouroboros.app

import notifai.Label
import notifai.Result
import notifai.Source
import org.junit.Assert.assertEquals
import org.junit.Test

class CountedAsTest {
    private fun counted(label: Label, source: Source, app: String = "jp.naver.line.android", text: String = "hello") =
        countedAs(Result(label, 0.5, source), app, "Ann", text, keywords = "boss, โปรเจกต์")

    @Test
    fun aConfidentModelDecidesAlone() {
        assertEquals(Label.WORK, counted(Label.WORK, Source.MODEL))
        assertEquals(Label.FUN, counted(Label.FUN, Source.MODEL, text = "boss party"))
    }

    @Test
    fun aSharedReelIsAlwaysPlay() {
        assertEquals(Label.FUN, counted(Label.WORK, Source.MODEL, text = "ส่งคลิป Reels ของ cat.daily"))
    }

    @Test
    fun unsureIsNotCountedAsWork() {
        assertEquals(Label.UNSURE, counted(Label.UNSURE, Source.FALLBACK))
    }

    @Test
    fun theUsersKeywordsAndWorkAppsWinWhenTheModelIsUnsure() {
        assertEquals(Label.WORK, counted(Label.FUN, Source.FALLBACK, text = "the boss said lol"))
        assertEquals(Label.WORK, counted(Label.UNSURE, Source.FALLBACK, app = "com.Slack"))
        assertEquals(Label.FUN, counted(Label.FUN, Source.FALLBACK))
    }
}
