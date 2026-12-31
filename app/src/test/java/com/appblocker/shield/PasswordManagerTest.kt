package com.appblocker.shield

import com.appblocker.shield.data.ChangePasswordResult
import com.appblocker.shield.data.PasswordManager
import com.appblocker.shield.data.PasswordStorage
import com.appblocker.shield.data.PasswordTier
import com.appblocker.shield.data.PasswordValidationResult
import com.appblocker.shield.data.VerificationResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class InMemoryPasswordStorage : PasswordStorage {
    override var passwordHash: String? = null
    override var passwordSalt: String? = null
    override var easyPasswordHash: String? = null
    override var easyPasswordSalt: String? = null
    override var uninstallPasswordHash: String? = null
    override var uninstallPasswordSalt: String? = null
    override var failedAttempts: Int = 0
    override var lockoutUntilMillis: Long = 0L
}

class PasswordManagerTest {

    @Test
    fun validatePasswordFormat_rejectsInvalidPasswords() {
        val manager = PasswordManager(InMemoryPasswordStorage())

        assertTrue(manager.validatePasswordFormat("") is PasswordValidationResult.Invalid)
        assertTrue(manager.validatePasswordFormat("   ") is PasswordValidationResult.Invalid)
        assertTrue(manager.validatePasswordFormat("ab12") is PasswordValidationResult.Invalid)
        assertTrue(manager.validatePasswordFormat("abcdef") is PasswordValidationResult.Invalid)
        assertTrue(manager.validatePasswordFormat("123456") is PasswordValidationResult.Invalid)
    }

    @Test
    fun validatePasswordFormat_acceptsAlphanumericMinLength6() {
        val manager = PasswordManager(InMemoryPasswordStorage())

        assertEquals(PasswordValidationResult.Valid, manager.validatePasswordFormat("abc123"))
        assertEquals(PasswordValidationResult.Valid, manager.validatePasswordFormat("Rahasia2026!"))
    }

    @Test
    fun setInitialPassword_andVerify_withUniqueSalts() {
        val storageA = InMemoryPasswordStorage()
        val storageB = InMemoryPasswordStorage()
        val managerA = PasswordManager(storageA)
        val managerB = PasswordManager(storageB)

        assertFalse(managerA.hasPassword())
        assertEquals(PasswordValidationResult.Valid, managerA.setInitialPassword("Secure123"))
        assertEquals(PasswordValidationResult.Valid, managerB.setInitialPassword("Secure123"))

        assertTrue(managerA.hasPassword())
        assertNotEquals(storageA.passwordSalt, storageB.passwordSalt)
        assertNotEquals(storageA.passwordHash, storageB.passwordHash)

        assertEquals(VerificationResult.Success, managerA.verifyPassword("Secure123"))
        val wrong = managerA.verifyPassword("Wrong123")
        assertTrue(wrong is VerificationResult.WrongPassword)
        assertEquals(4, (wrong as VerificationResult.WrongPassword).attemptsRemaining)
    }

    @Test
    fun changePassword_validatesOldAndNewPassword() {
        val manager = PasswordManager(InMemoryPasswordStorage())
        manager.setInitialPassword("OldPass1")

        val wrongOld = manager.changePassword("BadOld1", "NewPass2")
        assertTrue(wrongOld is ChangePasswordResult.Error)

        val invalidNew = manager.changePassword("OldPass1", "onlyletters")
        assertTrue(invalidNew is ChangePasswordResult.Error)

        val changed = manager.changePassword("OldPass1", "NewPass2")
        assertEquals(ChangePasswordResult.Success, changed)
        assertEquals(VerificationResult.Success, manager.verifyPassword("NewPass2"))
        assertTrue(manager.verifyPassword("OldPass1") is VerificationResult.WrongPassword)
    }

    @Test
    fun bruteForceLockout_triggersAfterFiveFailuresAndResetsAfterCooldown() {
        var now = 1_000_000L
        val manager = PasswordManager(InMemoryPasswordStorage(), clock = { now })
        manager.setInitialPassword("Guard99")

        repeat(4) { index ->
            val result = manager.verifyPassword("Wrong0")
            assertTrue(result is VerificationResult.WrongPassword)
            assertEquals(4 - index, (result as VerificationResult.WrongPassword).attemptsRemaining)
        }

        val fifth = manager.verifyPassword("Wrong0")
        assertTrue(fifth is VerificationResult.LockedOut)
        assertEquals(30, (fifth as VerificationResult.LockedOut).remainingSeconds)

        // Even the right password must be rejected during lockout
        val duringLockout = manager.verifyPassword("Guard99")
        assertTrue(duringLockout is VerificationResult.LockedOut)

        // Advance past 30 seconds
        now += 30_001L
        assertEquals(0, manager.getRemainingLockoutSeconds())
        assertEquals(VerificationResult.Success, manager.verifyPassword("Guard99"))
    }

    @Test
    fun easyPassword_requiresHardPasswordAndIsolatesTiers() {
        val manager = PasswordManager(InMemoryPasswordStorage())
        manager.setInitialPassword("HardPass99")

        assertFalse(manager.hasEasyPassword())
        // Fallback: before Easy password is set, EASY tier falls back to HARD password
        assertEquals(
            VerificationResult.Success,
            manager.verifyPassword("HardPass99", PasswordTier.EASY)
        )

        // Wrong hard password rejected
        assertTrue(
            manager.setOrChangeEasyPassword("WrongHard1", "Easy12") is ChangePasswordResult.Error
        )
        // Invalid easy password format rejected
        assertTrue(
            manager.setOrChangeEasyPassword("HardPass99", "abc") is ChangePasswordResult.Error
        )

        // Valid setup
        assertEquals(
            ChangePasswordResult.Success,
            manager.setOrChangeEasyPassword("HardPass99", "Easy12")
        )
        assertTrue(manager.hasEasyPassword())

        // Strict cross-tier isolation
        assertEquals(
            VerificationResult.Success,
            manager.verifyPassword("Easy12", PasswordTier.EASY)
        )
        assertEquals(
            VerificationResult.Success,
            manager.verifyPassword("HardPass99", PasswordTier.HARD)
        )
        assertTrue(
            manager.verifyPassword("Easy12", PasswordTier.HARD) is VerificationResult.WrongPassword
        )
        assertTrue(
            manager.verifyPassword("HardPass99", PasswordTier.EASY) is VerificationResult.WrongPassword
        )
    }

    @Test
    fun appLoginPassword_acceptsEasyOrHard_rejectsUninstallAndCountsSingleFailure() {
        val manager = PasswordManager(InMemoryPasswordStorage())
        manager.setInitialPassword("HardPass99")
        assertEquals(
            ChangePasswordResult.Success,
            manager.setOrChangeEasyPassword("HardPass99", "Easy12")
        )
        assertEquals(
            ChangePasswordResult.Success,
            manager.setOrChangeUninstallPassword("HardPass99", "Remove99")
        )

        assertEquals(VerificationResult.Success, manager.verifyAppLoginPassword("HardPass99"))
        assertEquals(VerificationResult.Success, manager.verifyAppLoginPassword("Easy12"))

        val wrongUninstall = manager.verifyAppLoginPassword("Remove99")
        assertTrue(wrongUninstall is VerificationResult.WrongPassword)
        assertEquals(4, (wrongUninstall as VerificationResult.WrongPassword).attemptsRemaining)
    }

    @Test
    fun uninstallPassword_creationAndChange_mustDifferFromHardAndEasy() {
        val manager = PasswordManager(InMemoryPasswordStorage())
        manager.setInitialPassword("HardPass99")
        assertEquals(
            ChangePasswordResult.Success,
            manager.setOrChangeEasyPassword("HardPass99", "Easy12")
        )

        assertFalse(manager.hasUninstallPassword())
        // Fallback before uninstall password is set
        assertEquals(
            VerificationResult.Success,
            manager.verifyPassword("HardPass99", PasswordTier.UNINSTALL)
        )

        // Creation requires HARD password and rejects matching HARD or EASY
        assertTrue(
            manager.setOrChangeUninstallPassword("Easy12", "Remove99") is ChangePasswordResult.Error
        )
        assertTrue(
            manager.setOrChangeUninstallPassword("HardPass99", "HardPass99") is ChangePasswordResult.Error
        )
        assertTrue(
            manager.setOrChangeUninstallPassword("HardPass99", "Easy12") is ChangePasswordResult.Error
        )

        assertEquals(
            ChangePasswordResult.Success,
            manager.setOrChangeUninstallPassword("HardPass99", "Remove99")
        )
        assertTrue(manager.hasUninstallPassword())

        // Strict isolation once configured
        assertEquals(
            VerificationResult.Success,
            manager.verifyPassword("Remove99", PasswordTier.UNINSTALL)
        )
        assertTrue(
            manager.verifyPassword("HardPass99", PasswordTier.UNINSTALL) is VerificationResult.WrongPassword
        )
        assertTrue(
            manager.verifyPassword("Easy12", PasswordTier.UNINSTALL) is VerificationResult.WrongPassword
        )

        // Changing UNINSTALL requires old UNINSTALL and rejects matching HARD or EASY
        assertTrue(
            manager.setOrChangeUninstallPassword("HardPass99", "Remove100") is ChangePasswordResult.Error
        )
        assertTrue(
            manager.setOrChangeUninstallPassword("Remove99", "HardPass99") is ChangePasswordResult.Error
        )
        assertTrue(
            manager.setOrChangeUninstallPassword("Remove99", "Easy12") is ChangePasswordResult.Error
        )
        assertEquals(
            ChangePasswordResult.Success,
            manager.setOrChangeUninstallPassword("Remove99", "Remove100")
        )
        assertEquals(
            VerificationResult.Success,
            manager.verifyPassword("Remove100", PasswordTier.UNINSTALL)
        )
    }

    @Test
    fun changingHardOrEasyPassword_rejectsMatchingUninstallPassword() {
        val manager = PasswordManager(InMemoryPasswordStorage())
        manager.setInitialPassword("HardPass99")
        assertEquals(
            ChangePasswordResult.Success,
            manager.setOrChangeEasyPassword("HardPass99", "Easy12")
        )
        assertEquals(
            ChangePasswordResult.Success,
            manager.setOrChangeUninstallPassword("HardPass99", "Remove99")
        )

        assertTrue(
            manager.changePassword("HardPass99", "Remove99") is ChangePasswordResult.Error
        )
        assertTrue(
            manager.setOrChangeEasyPassword("HardPass99", "Remove99") is ChangePasswordResult.Error
        )
        assertEquals(
            VerificationResult.Success,
            manager.verifyPassword("HardPass99", PasswordTier.HARD)
        )
        assertEquals(
            VerificationResult.Success,
            manager.verifyPassword("Easy12", PasswordTier.EASY)
        )
    }
}
