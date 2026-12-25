package com.appblocker.shield

import com.appblocker.shield.data.RelockPolicy
import com.appblocker.shield.data.UnlockSessionManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UnlockSessionManagerTest {

    @Test
    fun onScreenOff_staysUnlockedUntilLockAll() {
        var now = 10_000L
        val session = UnlockSessionManager(clock = { now })
        val pkg = "com.example.chrome"

        session.markUnlocked(pkg)
        session.onForegroundAppChanged(pkg, RelockPolicy.ON_SCREEN_OFF)
        session.onForegroundAppChanged("com.other.app", RelockPolicy.ON_SCREEN_OFF)
        now += 60 * 60 * 1000L

        assertTrue(session.isUnlocked(pkg, RelockPolicy.ON_SCREEN_OFF))

        session.lockAll()
        assertFalse(session.isUnlocked(pkg, RelockPolicy.ON_SCREEN_OFF))
    }

    @Test
    fun immediate_relocksWhenForegroundAppChanges() {
        val session = UnlockSessionManager()
        val pkg = "com.example.whatsapp"

        session.markUnlocked(pkg)
        session.onForegroundAppChanged(pkg, RelockPolicy.IMMEDIATE)
        assertTrue(session.isUnlocked(pkg, RelockPolicy.IMMEDIATE))

        session.onForegroundAppChanged("com.example.launcher", RelockPolicy.IMMEDIATE)
        assertFalse(session.isUnlocked(pkg, RelockPolicy.IMMEDIATE))
    }

    @Test
    fun afterFiveMinutes_expiresAfterFiveMinutes() {
        var now = 100_000L
        val session = UnlockSessionManager(clock = { now })
        val pkg = "com.example.instagram"

        session.markUnlocked(pkg)

        now += UnlockSessionManager.FIVE_MINUTES_MS - 1_000L
        assertTrue(session.isUnlocked(pkg, RelockPolicy.AFTER_5_MINUTES))

        now += 2_000L
        assertFalse(session.isUnlocked(pkg, RelockPolicy.AFTER_5_MINUTES))
    }

    @Test
    fun afterTenMinutes_expiresAtTenMinutesAndCanRelockAgain() {
        var now = 500_000L
        val session = UnlockSessionManager(clock = { now })
        val pkg = "com.ss.android.ugc.trill"

        session.markUnlocked(pkg)

        now += UnlockSessionManager.TEN_MINUTES_MS - 1_000L
        assertTrue(session.isUnlocked(pkg, RelockPolicy.AFTER_10_MINUTES))
        assertEquals(1_000L, session.getRemainingUnlockMillis(pkg, RelockPolicy.AFTER_10_MINUTES))

        now += 1_000L
        assertFalse(session.isUnlocked(pkg, RelockPolicy.AFTER_10_MINUTES))
        assertEquals(0L, session.getRemainingUnlockMillis(pkg, RelockPolicy.AFTER_10_MINUTES))

        // Re-entering password grants another full 10-minute session
        session.markUnlocked(pkg)
        assertTrue(session.isUnlocked(pkg, RelockPolicy.AFTER_10_MINUTES))
        assertEquals(
            UnlockSessionManager.TEN_MINUTES_MS,
            session.getRemainingUnlockMillis(pkg, RelockPolicy.AFTER_10_MINUTES)
        )
    }

    @Test
    fun settingsGuard_persistsWithinProtectedSystemPackagesAndClearsOnLockAll() {
        val session = UnlockSessionManager()
        val guardKey = UnlockSessionManager.SETTINGS_GUARD_KEY

        session.markUnlocked(guardKey)
        session.onForegroundAppChanged(
            newPackage = "com.android.settings",
            policy = RelockPolicy.IMMEDIATE,
            isProtectedSystemPackage = true
        )
        assertTrue(session.isUnlocked(guardKey, RelockPolicy.IMMEDIATE))

        session.onForegroundAppChanged(
            newPackage = "com.google.android.packageinstaller",
            policy = RelockPolicy.IMMEDIATE,
            isProtectedSystemPackage = true
        )
        assertTrue(session.isUnlocked(guardKey, RelockPolicy.IMMEDIATE))

        session.onForegroundAppChanged(
            newPackage = "com.example.random",
            policy = RelockPolicy.IMMEDIATE,
            isProtectedSystemPackage = false
        )
        assertFalse(session.isUnlocked(guardKey, RelockPolicy.IMMEDIATE))

        session.markUnlocked(guardKey)
        session.lockAll()
        assertFalse(session.isUnlocked(guardKey, RelockPolicy.ON_SCREEN_OFF))
    }

    @Test
    fun revokeUnlock_clearsOnlyTargetPackageSession() {
        val session = UnlockSessionManager()
        val tiktok = "com.ss.android.ugc.trill"
        val instagram = "com.instagram.android"

        session.markUnlocked(tiktok)
        session.markUnlocked(instagram)
        assertTrue(session.isUnlocked(tiktok, RelockPolicy.ON_SCREEN_OFF))
        assertTrue(session.isUnlocked(instagram, RelockPolicy.ON_SCREEN_OFF))

        // Simulate TikTok being reinstalled during the same screen-on session
        session.revokeUnlock(tiktok)
        assertFalse(session.isUnlocked(tiktok, RelockPolicy.ON_SCREEN_OFF))
        assertTrue(session.isUnlocked(instagram, RelockPolicy.ON_SCREEN_OFF))
    }
}
