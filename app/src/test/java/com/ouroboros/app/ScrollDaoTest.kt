package com.ouroboros.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScrollDaoTest {
    private val db = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext<Context>(), ScrollDatabase::class.java,
    ).build()

    @After
    fun close() = db.close()

    @Test
    fun secondsAddUpPerDayAndApp() = runBlocking {
        db.dao().add("2026-12-25", "ig", 60)
        db.dao().add("2026-12-25", "ig", 30)
        db.dao().add("2026-12-26", "ig", 5)
        assertEquals(
            listOf(ScrollMinute("2026-12-25", "ig", 90), ScrollMinute("2026-12-26", "ig", 5)),
            db.dao().since("2026-12-25").first(),
        )
    }
}
