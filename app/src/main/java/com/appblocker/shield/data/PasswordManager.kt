package com.appblocker.shield.data

import android.content.Context
import android.content.SharedPreferences
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlin.math.ceil

enum class PasswordTier(val label: String) {
    EASY("Password Mudah"),
    HARD("Password Sulit"),
    UNINSTALL("Password Hapus")
}

interface PasswordStorage {
    var passwordHash: String?
    var passwordSalt: String?
    var easyPasswordHash: String?
        get() = null
        set(_) {}
    var easyPasswordSalt: String?
        get() = null
        set(_) {}
    var uninstallPasswordHash: String?
        get() = null
        set(_) {}
    var uninstallPasswordSalt: String?
        get() = null
        set(_) {}
    var failedAttempts: Int
    var lockoutUntilMillis: Long
}

class SharedPreferencesPasswordStorage(context: Context) : PasswordStorage {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override var passwordHash: String?
        get() = prefs.getString(KEY_PASSWORD_HASH, null)
        set(value) {
            prefs.edit().putString(KEY_PASSWORD_HASH, value).apply()
        }

    override var passwordSalt: String?
        get() = prefs.getString(KEY_PASSWORD_SALT, null)
        set(value) {
            prefs.edit().putString(KEY_PASSWORD_SALT, value).apply()
        }

    override var easyPasswordHash: String?
        get() = prefs.getString(KEY_EASY_PASSWORD_HASH, null)
        set(value) {
            prefs.edit().putString(KEY_EASY_PASSWORD_HASH, value).apply()
        }

    override var easyPasswordSalt: String?
        get() = prefs.getString(KEY_EASY_PASSWORD_SALT, null)
        set(value) {
            prefs.edit().putString(KEY_EASY_PASSWORD_SALT, value).apply()
        }

    override var uninstallPasswordHash: String?
        get() = prefs.getString(KEY_UNINSTALL_PASSWORD_HASH, null)
        set(value) {
            prefs.edit().putString(KEY_UNINSTALL_PASSWORD_HASH, value).apply()
        }

    override var uninstallPasswordSalt: String?
        get() = prefs.getString(KEY_UNINSTALL_PASSWORD_SALT, null)
        set(value) {
            prefs.edit().putString(KEY_UNINSTALL_PASSWORD_SALT, value).apply()
        }

    override var failedAttempts: Int
        get() = prefs.getInt(KEY_FAILED_ATTEMPTS, 0)
        set(value) {
            prefs.edit().putInt(KEY_FAILED_ATTEMPTS, value).apply()
        }

    override var lockoutUntilMillis: Long
        get() = prefs.getLong(KEY_LOCKOUT_UNTIL, 0L)
        set(value) {
            prefs.edit().putLong(KEY_LOCKOUT_UNTIL, value).apply()
        }

    companion object {
        private const val PREFS_NAME = "appshield_security"
        private const val KEY_PASSWORD_HASH = "password_hash"
        private const val KEY_PASSWORD_SALT = "password_salt"
        private const val KEY_EASY_PASSWORD_HASH = "easy_password_hash"
        private const val KEY_EASY_PASSWORD_SALT = "easy_password_salt"
        private const val KEY_UNINSTALL_PASSWORD_HASH = "uninstall_password_hash"
        private const val KEY_UNINSTALL_PASSWORD_SALT = "uninstall_password_salt"
        private const val KEY_FAILED_ATTEMPTS = "failed_attempts"
        private const val KEY_LOCKOUT_UNTIL = "lockout_until_millis"
    }
}

sealed class PasswordValidationResult {
    data object Valid : PasswordValidationResult()
    data class Invalid(val message: String) : PasswordValidationResult()
}

sealed class VerificationResult {
    data object Success : VerificationResult()
    data class WrongPassword(val attemptsRemaining: Int) : VerificationResult()
    data class LockedOut(val remainingSeconds: Int) : VerificationResult()
}

sealed class ChangePasswordResult {
    data object Success : ChangePasswordResult()
    data class Error(val message: String) : ChangePasswordResult()
    data class LockedOut(val remainingSeconds: Int) : ChangePasswordResult()
}

class PasswordManager(
    private val storage: PasswordStorage,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private val secureRandom = SecureRandom()

    fun hasPassword(): Boolean = hasHardPassword()

    fun hasHardPassword(): Boolean {
        return !storage.passwordHash.isNullOrEmpty() && !storage.passwordSalt.isNullOrEmpty()
    }

    fun hasEasyPassword(): Boolean {
        return !storage.easyPasswordHash.isNullOrEmpty() && !storage.easyPasswordSalt.isNullOrEmpty()
    }

    fun hasUninstallPassword(): Boolean {
        return !storage.uninstallPasswordHash.isNullOrEmpty() &&
            !storage.uninstallPasswordSalt.isNullOrEmpty()
    }

    fun validatePasswordFormat(password: String): PasswordValidationResult {
        if (password.isBlank()) {
            return PasswordValidationResult.Invalid("Password tidak boleh kosong.")
        }
        if (password.length < MIN_PASSWORD_LENGTH) {
            return PasswordValidationResult.Invalid(
                "Password minimal $MIN_PASSWORD_LENGTH karakter."
            )
        }
        val hasLetter = password.any { it.isLetter() }
        val hasDigit = password.any { it.isDigit() }
        if (!hasLetter || !hasDigit) {
            return PasswordValidationResult.Invalid(
                "Password harus mengandung kombinasi huruf dan angka."
            )
        }
        return PasswordValidationResult.Valid
    }

    fun setInitialPassword(password: String): PasswordValidationResult {
        val validation = validatePasswordFormat(password)
        if (validation is PasswordValidationResult.Invalid) {
            return validation
        }
        saveHashedPassword(password, PasswordTier.HARD)
        resetFailures()
        return PasswordValidationResult.Valid
    }

    fun getRemainingLockoutSeconds(): Int {
        val remainingMs = storage.lockoutUntilMillis - clock()
        if (remainingMs <= 0L) {
            if (storage.lockoutUntilMillis != 0L) {
                storage.lockoutUntilMillis = 0L
                storage.failedAttempts = 0
            }
            return 0
        }
        return ceil(remainingMs / 1000.0).toInt().coerceAtLeast(1)
    }

    fun verifyPassword(
        password: String,
        tier: PasswordTier = PasswordTier.HARD
    ): VerificationResult {
        val lockoutSeconds = getRemainingLockoutSeconds()
        if (lockoutSeconds > 0) {
            return VerificationResult.LockedOut(lockoutSeconds)
        }

        val (savedHash, savedSalt) = when (tier) {
            PasswordTier.HARD -> storage.passwordHash to storage.passwordSalt
            PasswordTier.EASY -> {
                if (hasEasyPassword()) {
                    storage.easyPasswordHash to storage.easyPasswordSalt
                } else {
                    storage.passwordHash to storage.passwordSalt
                }
            }
            PasswordTier.UNINSTALL -> {
                if (hasUninstallPassword()) {
                    storage.uninstallPasswordHash to storage.uninstallPasswordSalt
                } else {
                    storage.passwordHash to storage.passwordSalt
                }
            }
        }

        if (savedHash.isNullOrEmpty() || savedSalt.isNullOrEmpty()) {
            return VerificationResult.WrongPassword(MAX_FAILED_ATTEMPTS)
        }

        if (matchesStoredHash(password, savedHash, savedSalt)) {
            resetFailures()
            return VerificationResult.Success
        }

        return recordFailedAttempt()
    }

    fun verifyAppLoginPassword(password: String): VerificationResult {
        val lockoutSeconds = getRemainingLockoutSeconds()
        if (lockoutSeconds > 0) {
            return VerificationResult.LockedOut(lockoutSeconds)
        }

        if (!hasHardPassword()) {
            return VerificationResult.WrongPassword(MAX_FAILED_ATTEMPTS)
        }

        val matchesHard = matchesStoredHash(password, storage.passwordHash, storage.passwordSalt)
        val matchesEasy = hasEasyPassword() &&
            matchesStoredHash(password, storage.easyPasswordHash, storage.easyPasswordSalt)

        if (matchesHard || matchesEasy) {
            resetFailures()
            return VerificationResult.Success
        }

        return recordFailedAttempt()
    }

    private fun matchesStoredHash(
        password: String,
        savedHash: String?,
        savedSalt: String?
    ): Boolean {
        if (savedHash.isNullOrEmpty() || savedSalt.isNullOrEmpty()) {
            return false
        }
        val saltBytes = Base64.getDecoder().decode(savedSalt)
        val expectedHashBytes = Base64.getDecoder().decode(savedHash)
        val actualHashBytes = hashPassword(password, saltBytes)
        return MessageDigest.isEqual(expectedHashBytes, actualHashBytes)
    }

    private fun recordFailedAttempt(): VerificationResult {
        val failures = storage.failedAttempts + 1
        if (failures >= MAX_FAILED_ATTEMPTS) {
            storage.failedAttempts = failures
            storage.lockoutUntilMillis = clock() + LOCKOUT_DURATION_MS
            val seconds = ceil(LOCKOUT_DURATION_MS / 1000.0).toInt()
            return VerificationResult.LockedOut(seconds)
        }

        storage.failedAttempts = failures
        return VerificationResult.WrongPassword(MAX_FAILED_ATTEMPTS - failures)
    }

    fun changePassword(
        currentPassword: String,
        newPassword: String
    ): ChangePasswordResult {
        val verification = verifyPassword(currentPassword, PasswordTier.HARD)
        when (verification) {
            is VerificationResult.LockedOut -> {
                return ChangePasswordResult.LockedOut(verification.remainingSeconds)
            }
            is VerificationResult.WrongPassword -> {
                return ChangePasswordResult.Error(
                    "Password Sulit lama salah. Sisa percobaan: ${verification.attemptsRemaining}."
                )
            }
            VerificationResult.Success -> Unit
        }

        val validation = validatePasswordFormat(newPassword)
        if (validation is PasswordValidationResult.Invalid) {
            return ChangePasswordResult.Error(validation.message)
        }

        if (hasUninstallPassword() &&
            matchesStoredHash(
                newPassword,
                storage.uninstallPasswordHash,
                storage.uninstallPasswordSalt
            )
        ) {
            return ChangePasswordResult.Error(
                "Password Sulit tidak boleh sama dengan Password Hapus."
            )
        }

        saveHashedPassword(newPassword, PasswordTier.HARD)
        resetFailures()
        return ChangePasswordResult.Success
    }

    fun setOrChangeEasyPassword(
        hardPassword: String,
        newEasyPassword: String
    ): ChangePasswordResult {
        val verification = verifyPassword(hardPassword, PasswordTier.HARD)
        when (verification) {
            is VerificationResult.LockedOut -> {
                return ChangePasswordResult.LockedOut(verification.remainingSeconds)
            }
            is VerificationResult.WrongPassword -> {
                return ChangePasswordResult.Error(
                    "Password Sulit salah. Sisa percobaan: ${verification.attemptsRemaining}."
                )
            }
            VerificationResult.Success -> Unit
        }

        val validation = validatePasswordFormat(newEasyPassword)
        if (validation is PasswordValidationResult.Invalid) {
            return ChangePasswordResult.Error(validation.message)
        }

        if (hasUninstallPassword() &&
            matchesStoredHash(
                newEasyPassword,
                storage.uninstallPasswordHash,
                storage.uninstallPasswordSalt
            )
        ) {
            return ChangePasswordResult.Error(
                "Password Mudah tidak boleh sama dengan Password Hapus."
            )
        }

        saveHashedPassword(newEasyPassword, PasswordTier.EASY)
        resetFailures()
        return ChangePasswordResult.Success
    }

    fun setOrChangeUninstallPassword(
        verificationPassword: String,
        newUninstallPassword: String
    ): ChangePasswordResult {
        val isUpdating = hasUninstallPassword()
        val verificationTier = if (isUpdating) PasswordTier.UNINSTALL else PasswordTier.HARD
        val verification = verifyPassword(verificationPassword, verificationTier)
        when (verification) {
            is VerificationResult.LockedOut -> {
                return ChangePasswordResult.LockedOut(verification.remainingSeconds)
            }
            is VerificationResult.WrongPassword -> {
                val message = if (isUpdating) {
                    "Password Hapus lama salah. Sisa percobaan: ${verification.attemptsRemaining}."
                } else {
                    "Password Sulit salah. Sisa percobaan: ${verification.attemptsRemaining}."
                }
                return ChangePasswordResult.Error(message)
            }
            VerificationResult.Success -> Unit
        }

        val validation = validatePasswordFormat(newUninstallPassword)
        if (validation is PasswordValidationResult.Invalid) {
            return ChangePasswordResult.Error(validation.message)
        }

        if (matchesStoredHash(newUninstallPassword, storage.passwordHash, storage.passwordSalt)) {
            return ChangePasswordResult.Error(
                "Password Hapus tidak boleh sama dengan Password Sulit."
            )
        }

        if (hasEasyPassword() &&
            matchesStoredHash(
                newUninstallPassword,
                storage.easyPasswordHash,
                storage.easyPasswordSalt
            )
        ) {
            return ChangePasswordResult.Error(
                "Password Hapus tidak boleh sama dengan Password Mudah."
            )
        }

        saveHashedPassword(newUninstallPassword, PasswordTier.UNINSTALL)
        resetFailures()
        return ChangePasswordResult.Success
    }

    private fun saveHashedPassword(password: String, tier: PasswordTier) {
        val salt = ByteArray(SALT_LENGTH_BYTES)
        secureRandom.nextBytes(salt)
        val hash = hashPassword(password, salt)
        val saltB64 = Base64.getEncoder().encodeToString(salt)
        val hashB64 = Base64.getEncoder().encodeToString(hash)
        when (tier) {
            PasswordTier.HARD -> {
                storage.passwordSalt = saltB64
                storage.passwordHash = hashB64
            }
            PasswordTier.EASY -> {
                storage.easyPasswordSalt = saltB64
                storage.easyPasswordHash = hashB64
            }
            PasswordTier.UNINSTALL -> {
                storage.uninstallPasswordSalt = saltB64
                storage.uninstallPasswordHash = hashB64
            }
        }
    }

    private fun resetFailures() {
        storage.failedAttempts = 0
        storage.lockoutUntilMillis = 0L
    }

    private fun hashPassword(password: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(
            password.toCharArray(),
            salt,
            PBKDF2_ITERATIONS,
            KEY_LENGTH_BITS
        )
        return try {
            val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    companion object {
        const val MIN_PASSWORD_LENGTH = 6
        const val MAX_FAILED_ATTEMPTS = 5
        const val LOCKOUT_DURATION_MS = 30_000L

        private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
        private const val PBKDF2_ITERATIONS = 120_000
        private const val KEY_LENGTH_BITS = 256
        private const val SALT_LENGTH_BYTES = 16
    }
}
