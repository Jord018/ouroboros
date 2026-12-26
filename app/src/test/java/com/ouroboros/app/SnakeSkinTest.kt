package com.ouroboros.app

import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SnakeSkinTest {
    @Test
    fun `a picked colour is kept until the user goes back to one for each app`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        assertNull(snakeSkin(context).first())
        setSnakeSkin(context, Skin.REDDIT)
        assertEquals(Skin.REDDIT, snakeSkin(context).first())
        setSnakeSkin(context, null)
        assertNull(snakeSkin(context).first())
    }
}
