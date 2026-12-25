package com.ouroboros.app

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.pm.ResolveInfo
import android.content.pm.ServiceInfo
import android.view.accessibility.AccessibilityManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.util.ReflectionHelpers

@RunWith(AndroidJUnit4::class)
class WatcherEnabledTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun enabledWhenOurServiceIsOn() {
        enableServicesFrom("com.other.reader", context.packageName)
        assertTrue(isWatcherEnabled(context))
    }

    @Test
    fun notEnabledWhenOnlyAnotherAppsServiceIsOn() {
        enableServicesFrom("com.other.reader")
        assertFalse(isWatcherEnabled(context))
    }

    private fun enableServicesFrom(vararg packages: String) {
        val services = packages.map { pkg ->
            val resolveInfo = ResolveInfo().apply { serviceInfo = ServiceInfo().apply { packageName = pkg } }
            AccessibilityServiceInfo().also { ReflectionHelpers.setField(it, "mResolveInfo", resolveInfo) }
        }
        shadowOf(context.getSystemService(AccessibilityManager::class.java))
            .setEnabledAccessibilityServiceList(services)
    }
}
