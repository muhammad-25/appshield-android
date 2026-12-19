package com.appblocker.shield.data

class UnlockSessionManager(
    private val clock: () -> Long = System::currentTimeMillis
) {
    private val unlockedAtByKey = mutableMapOf<String, Long>()
    private var lastForegroundPackage: String? = null

    @Synchronized
    fun markUnlocked(key: String) {
        unlockedAtByKey[key] = clock()
    }

    @Synchronized
    fun isUnlocked(key: String, policy: RelockPolicy): Boolean {
        val unlockedAt = unlockedAtByKey[key] ?: return false
        return when (policy) {
            RelockPolicy.ON_SCREEN_OFF -> true
            RelockPolicy.IMMEDIATE -> true
            RelockPolicy.AFTER_5_MINUTES -> {
                val elapsed = clock() - unlockedAt
                if (elapsed >= FIVE_MINUTES_MS) {
                    unlockedAtByKey.remove(key)
                    false
                } else {
                    true
                }
            }
        }
    }

    @Synchronized
    fun onForegroundAppChanged(
        newPackage: String,
        policy: RelockPolicy,
        isProtectedSystemPackage: Boolean = false
    ) {
        val previous = lastForegroundPackage
        lastForegroundPackage = newPackage

        if (previous != null && previous != newPackage) {
            if (policy == RelockPolicy.IMMEDIATE) {
                val keysToRemove = unlockedAtByKey.keys.filter { key ->
                    if (key == SETTINGS_GUARD_KEY) {
                        !isProtectedSystemPackage
                    } else {
                        key != newPackage
                    }
                }
                keysToRemove.forEach { unlockedAtByKey.remove(it) }
            }
        }
    }

    @Synchronized
    fun revokeUnlock(key: String) {
        unlockedAtByKey.remove(key)
    }

    @Synchronized
    fun lockAll() {
        unlockedAtByKey.clear()
        lastForegroundPackage = null
    }

    companion object {
        const val SETTINGS_GUARD_KEY = "__SETTINGS_GUARD__"
        const val FIVE_MINUTES_MS = 5 * 60 * 1000L
    }
}
