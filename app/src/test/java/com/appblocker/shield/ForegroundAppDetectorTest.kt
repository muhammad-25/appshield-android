package com.appblocker.shield

import com.appblocker.shield.service.ForegroundAppDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ForegroundAppDetectorTest {

    @Test
    fun resolveLatestForegroundPackage_returnsLatestResumedApp() {
        val events = listOf(
            ForegroundAppDetector.EVENT_ACTIVITY_RESUMED to "com.android.launcher",
            2 to "com.android.launcher", // paused
            ForegroundAppDetector.EVENT_ACTIVITY_RESUMED to "com.ss.android.ugc.trill",
            23 to "com.ss.android.ugc.trill" // other event
        )

        val result = ForegroundAppDetector.resolveLatestForegroundPackage(events, null)
        assertEquals("com.ss.android.ugc.trill", result)
    }

    @Test
    fun resolveLatestForegroundPackage_preservesPreviousWhenNoResumeEvent() {
        val events = listOf(
            2 to "com.ss.android.ugc.trill",
            23 to "com.ss.android.ugc.trill"
        )

        val result = ForegroundAppDetector.resolveLatestForegroundPackage(
            events = events,
            previous = "com.ss.android.ugc.trill"
        )
        assertEquals("com.ss.android.ugc.trill", result)
        assertNull(ForegroundAppDetector.resolveLatestForegroundPackage(emptyList(), null))
    }

    @Test
    fun resolveLatestForegroundPackage_switchesToNewApp() {
        val events = listOf(
            ForegroundAppDetector.EVENT_ACTIVITY_RESUMED to "com.instagram.android"
        )

        val result = ForegroundAppDetector.resolveLatestForegroundPackage(
            events = events,
            previous = "com.ss.android.ugc.trill"
        )
        assertEquals("com.instagram.android", result)
    }
}
