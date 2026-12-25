package com.ouroboros.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedClassifierTest {
    @Test
    fun chatScreensAreRecognised() {
        assertTrue(isChatScreen("app", "androidx.recyclerview.widget.RecyclerView", "com.instagram.android:id/direct_thread_list"))
        assertTrue(isChatScreen("app", "android.widget.ListView", "com.facebook.katana:id/message_list"))
        assertTrue(isChatScreen("app", "com.reddit.chat.ChatListView", null))
    }

    // Recorded on the demo phone: Instagram's DM screens are Compose views without ids.
    @Test
    fun instagramDmIsRecognisedByItsBareComposeView() {
        assertTrue(isChatScreen("com.instagram.android", "android.view.View", null))
        assertFalse(isChatScreen("com.instagram.android", "androidx.viewpager.widget.ViewPager", "com.instagram.android:id/clips_viewer_view_pager"))
        assertFalse(isChatScreen("com.instagram.android", "androidx.recyclerview.widget.RecyclerView", "android:id/list"))
        assertFalse(isChatScreen("com.facebook.katana", "android.view.View", null))
    }

    @Test
    fun feedScreensAreNot() {
        assertFalse(isChatScreen("app", "androidx.viewpager.widget.ViewPager", "com.instagram.android:id/clips_viewer_view_pager"))
        assertFalse(isChatScreen("app", "androidx.recyclerview.widget.RecyclerView", "com.reddit.frontpage:id/redirect_admin_list"))
        assertFalse(isChatScreen("app", null, null))
    }
}
