package com.ouroboros.app

import android.content.Context
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowWindowManagerImpl

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp-port")
class TurnedCardTest {
    @Test
    fun cardIsLaidOutAgainWhenThePhoneIsTurned() {
        val service = Robolectric.buildService(ScrollWatcherService::class.java).create().get()
        val overlay = SnakeOverlay(service)
        overlay.javaClass.getDeclaredMethod("invite", String::class.java, String::class.java)
            .apply { isAccessible = true }.invoke(overlay, null, "")
        fun cards(): List<View> =
            (shadowOf(service.getSystemService(Context.WINDOW_SERVICE) as WindowManager) as ShadowWindowManagerImpl).views
        assertEquals(LinearLayout.VERTICAL, (cards().single() as LinearLayout).orientation)

        RuntimeEnvironment.setQualifiers("w640dp-h360dp-land")
        overlay.onTurned()
        assertEquals(LinearLayout.HORIZONTAL, (cards().single() as LinearLayout).orientation)

        overlay.hide()
        overlay.onTurned()
        assertEquals("a closed card stays closed", 0, cards().size)
    }
}
