package com.appblocker.shield

import com.appblocker.shield.data.HardLockPolicy
import com.appblocker.shield.data.PasswordTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HardLockPolicyTest {

    @Test
    fun whenDisabled_allTransitionsAreAllowed() {
        assertFalse(HardLockPolicy.isPermanentlyLocked(PasswordTier.HARD, false))
        assertFalse(HardLockPolicy.isPermanentlyLocked(PasswordTier.EASY, false))
        assertFalse(HardLockPolicy.isPermanentlyLocked(null, false))

        assertTrue(HardLockPolicy.canChangeTier(PasswordTier.HARD, null, false))
        assertTrue(HardLockPolicy.canChangeTier(PasswordTier.HARD, PasswordTier.EASY, false))
        assertTrue(HardLockPolicy.canChangeTier(PasswordTier.EASY, null, false))
        assertTrue(HardLockPolicy.canChangeTier(null, PasswordTier.HARD, false))

        assertNull(HardLockPolicy.resolveTierTransition(PasswordTier.HARD, null, false))
        assertEquals(
            PasswordTier.EASY,
            HardLockPolicy.resolveTierTransition(PasswordTier.HARD, PasswordTier.EASY, false)
        )
        assertNull(HardLockPolicy.resolveTierTransition(PasswordTier.EASY, null, false))
        assertEquals(
            PasswordTier.HARD,
            HardLockPolicy.resolveTierTransition(null, PasswordTier.HARD, false)
        )
    }

    @Test
    fun whenEnabled_hardTierIsPermanentlyLocked() {
        assertTrue(HardLockPolicy.isPermanentlyLocked(PasswordTier.HARD, true))
        assertFalse(HardLockPolicy.isPermanentlyLocked(PasswordTier.EASY, true))
        assertFalse(HardLockPolicy.isPermanentlyLocked(null, true))

        assertFalse(HardLockPolicy.canChangeTier(PasswordTier.HARD, null, true))
        assertFalse(HardLockPolicy.canChangeTier(PasswordTier.HARD, PasswordTier.EASY, true))
        assertTrue(HardLockPolicy.canChangeTier(PasswordTier.HARD, PasswordTier.HARD, true))

        assertEquals(
            PasswordTier.HARD,
            HardLockPolicy.resolveTierTransition(PasswordTier.HARD, null, true)
        )
        assertEquals(
            PasswordTier.HARD,
            HardLockPolicy.resolveTierTransition(PasswordTier.HARD, PasswordTier.EASY, true)
        )
        assertEquals(
            PasswordTier.HARD,
            HardLockPolicy.resolveTierTransition(PasswordTier.HARD, PasswordTier.HARD, true)
        )
    }

    @Test
    fun whenEnabled_offAndEasyAppsRemainChangeableAndPromotable() {
        assertTrue(HardLockPolicy.canChangeTier(null, PasswordTier.EASY, true))
        assertTrue(HardLockPolicy.canChangeTier(PasswordTier.EASY, null, true))
        assertTrue(HardLockPolicy.canChangeTier(null, PasswordTier.HARD, true))
        assertTrue(HardLockPolicy.canChangeTier(PasswordTier.EASY, PasswordTier.HARD, true))

        assertEquals(
            PasswordTier.EASY,
            HardLockPolicy.resolveTierTransition(null, PasswordTier.EASY, true)
        )
        assertNull(HardLockPolicy.resolveTierTransition(PasswordTier.EASY, null, true))
        assertEquals(
            PasswordTier.HARD,
            HardLockPolicy.resolveTierTransition(null, PasswordTier.HARD, true)
        )
        assertEquals(
            PasswordTier.HARD,
            HardLockPolicy.resolveTierTransition(PasswordTier.EASY, PasswordTier.HARD, true)
        )
    }
}
