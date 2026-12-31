package com.appblocker.shield.data

object HardLockPolicy {
    fun isPermanentlyLocked(
        currentTier: PasswordTier?,
        permanentHardLockEnabled: Boolean
    ): Boolean {
        return permanentHardLockEnabled && currentTier == PasswordTier.HARD
    }

    fun canChangeTier(
        currentTier: PasswordTier?,
        targetTier: PasswordTier?,
        permanentHardLockEnabled: Boolean
    ): Boolean {
        if (isPermanentlyLocked(currentTier, permanentHardLockEnabled)) {
            return targetTier == PasswordTier.HARD
        }
        return true
    }

    fun resolveTierTransition(
        currentTier: PasswordTier?,
        targetTier: PasswordTier?,
        permanentHardLockEnabled: Boolean
    ): PasswordTier? {
        return if (canChangeTier(currentTier, targetTier, permanentHardLockEnabled)) {
            targetTier
        } else {
            currentTier
        }
    }
}
