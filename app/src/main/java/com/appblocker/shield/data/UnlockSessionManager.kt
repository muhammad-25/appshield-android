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
            RelockPolicy.AFTER_5_MINUTES -> checkTimedUnlock(key, unlockedAt, FIVE_MINUTES_MS)
            RelockPolicy.AFTER_10_MINUTES -> checkTimedUnlock(key, unlockedAt, TEN_MINUTES_MS)
        }
    }

    @Synchronized
    fun getRemainingUnlockMillis(key: String, policy: RelockPolicy): Long {
        val unlockedAt = unlockedAtByKey[key] ?: return 0L
        return when (policy) {
            RelockPolicy.ON_SCREEN_OFF, RelockPolicy.IMMEDIATE -> Long.MAX_VALUE
            RelockPolicy.AFTER_5_MINUTES -> {
                val remaining = FIVE_MINUTES_MS - (clock() - unlockedAt)
                if (remaining <= 0L) {
                    unlockedAtByKey.remove(key)
                    0L
                } else {
                    remaining
                }
            }
            RelockPolicy.AFTER_10_MINUTES -> {
                val remaining = TEN_MINUTES_MS - (clock() - unlockedAt)
                if (remaining <= 0L) {
                    unlockedAtByKey.remove(key)
                    0L
                } else {
                    remaining
                }
            }
        }
    }

    private fun checkTimedUnlock(key: String, unlockedAt: Long, durationMs: Long): Boolean {
        val elapsed = clock() - unlockedAt
        return if (elapsed >= durationMs) {
            unlockedAtByKey.remove(key)
            false
        } else {
            true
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
        const val TEN_MINUTES_MS = 10 * 60 * 1000L
    }
}
