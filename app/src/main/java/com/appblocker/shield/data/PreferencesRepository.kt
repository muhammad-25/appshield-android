package com.appblocker.shield.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class RelockPolicy(val label: String, val description: String) {
    AFTER_10_MINUTES(
        label = "Setelah 10 menit",
        description = "Aplikasi hanya terbuka selama 10 menit setelah password dimasukkan, lalu langsung meminta password lagi."
    ),
    AFTER_5_MINUTES(
        label = "Setelah 5 menit",
        description = "Otomatis mengunci ulang 5 menit setelah password dimasukkan."
    ),
    IMMEDIATE(
        label = "Langsung saat keluar aplikasi",
        description = "Langsung mengunci kembali begitu Anda berpindah ke aplikasi lain."
    ),
    ON_SCREEN_OFF(
        label = "Saat layar mati",
        description = "Aplikasi tetap terbuka sampai layar HP dimatikan atau dikunci."
    )
}

class PreferencesRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _blockedAppTiers = MutableStateFlow(loadBlockedAppTiers())
    val blockedAppTiers: StateFlow<Map<String, PasswordTier>> = _blockedAppTiers.asStateFlow()

    private val _blockedPackages = MutableStateFlow(_blockedAppTiers.value.keys.toSet())
    val blockedPackages: StateFlow<Set<String>> = _blockedPackages.asStateFlow()

    private val _antiUninstallEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_ANTI_UNINSTALL, true)
    )
    val antiUninstallEnabled: StateFlow<Boolean> = _antiUninstallEnabled.asStateFlow()

    private val _strictSettingsLock = MutableStateFlow(
        prefs.getBoolean(KEY_STRICT_SETTINGS, false)
    )
    val strictSettingsLock: StateFlow<Boolean> = _strictSettingsLock.asStateFlow()

    private val _hideFromRecents = MutableStateFlow(
        prefs.getBoolean(KEY_HIDE_FROM_RECENTS, true)
    )
    val hideFromRecents: StateFlow<Boolean> = _hideFromRecents.asStateFlow()

    private val _permanentHardLock = MutableStateFlow(
        prefs.getBoolean(KEY_PERMANENT_HARD_LOCK, false)
    )
    val permanentHardLock: StateFlow<Boolean> = _permanentHardLock.asStateFlow()

    private val _relockPolicy = MutableStateFlow(loadRelockPolicy())
    val relockPolicy: StateFlow<RelockPolicy> = _relockPolicy.asStateFlow()

    fun getLockTier(packageName: String): PasswordTier? {
        return _blockedAppTiers.value[packageName]
    }

    fun isAppPermanentlyHardLocked(packageName: String): Boolean {
        return HardLockPolicy.isPermanentlyLocked(
            currentTier = _blockedAppTiers.value[packageName],
            permanentHardLockEnabled = _permanentHardLock.value
        )
    }

    fun enablePermanentHardLock() {
        if (_permanentHardLock.value) return
        prefs.edit().putBoolean(KEY_PERMANENT_HARD_LOCK, true).apply()
        _permanentHardLock.value = true
    }

    fun setAppLockTier(packageName: String, tier: PasswordTier?): Boolean {
        val currentTier = _blockedAppTiers.value[packageName]
        if (!HardLockPolicy.canChangeTier(currentTier, tier, _permanentHardLock.value)) {
            return false
        }

        val updatedMap = _blockedAppTiers.value.toMutableMap()
        if (tier == null) {
            updatedMap.remove(packageName)
        } else {
            updatedMap[packageName] = tier
        }

        val hardSet = updatedMap.filterValues { it == PasswordTier.HARD }.keys
        val easySet = updatedMap.filterValues { it == PasswordTier.EASY }.keys

        prefs.edit()
            .putStringSet(KEY_BLOCKED_PACKAGES, HashSet(hardSet))
            .putStringSet(KEY_EASY_BLOCKED_PACKAGES, HashSet(easySet))
            .apply()

        val immutable = updatedMap.toMap()
        _blockedAppTiers.value = immutable
        _blockedPackages.value = immutable.keys.toSet()
        return true
    }

    fun toggleAppBlocked(packageName: String) {
        if (isAppBlocked(packageName)) {
            setAppLockTier(packageName, null)
        } else {
            setAppLockTier(packageName, PasswordTier.HARD)
        }
    }

    fun setAppBlocked(packageName: String, blocked: Boolean) {
        setAppLockTier(packageName, if (blocked) PasswordTier.HARD else null)
    }

    fun isAppBlocked(packageName: String): Boolean {
        return _blockedAppTiers.value.containsKey(packageName)
    }

    fun setAntiUninstallEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ANTI_UNINSTALL, enabled).apply()
        _antiUninstallEnabled.value = enabled
    }

    fun setStrictSettingsLock(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_STRICT_SETTINGS, enabled).apply()
        _strictSettingsLock.value = enabled
    }

    fun setHideFromRecents(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HIDE_FROM_RECENTS, enabled).apply()
        _hideFromRecents.value = enabled
    }

    fun setRelockPolicy(policy: RelockPolicy) {
        prefs.edit().putString(KEY_RELOCK_POLICY, policy.name).apply()
        _relockPolicy.value = policy
    }

    private fun loadBlockedAppTiers(): Map<String, PasswordTier> {
        val hardPackages = prefs.getStringSet(KEY_BLOCKED_PACKAGES, emptySet()) ?: emptySet()
        val easyPackages = prefs.getStringSet(KEY_EASY_BLOCKED_PACKAGES, emptySet()) ?: emptySet()
        val map = linkedMapOf<String, PasswordTier>()
        // Easy loaded first so HARD takes precedence if a package ever appeared in both
        easyPackages.forEach { map[it] = PasswordTier.EASY }
        hardPackages.forEach { map[it] = PasswordTier.HARD }
        return map.toMap()
    }

    private fun loadRelockPolicy(): RelockPolicy {
        if (!prefs.getBoolean(KEY_MIGRATED_10M_DEFAULT, false)) {
            prefs.edit()
                .putString(KEY_RELOCK_POLICY, RelockPolicy.AFTER_10_MINUTES.name)
                .putBoolean(KEY_MIGRATED_10M_DEFAULT, true)
                .apply()
            return RelockPolicy.AFTER_10_MINUTES
        }
        val raw = prefs.getString(KEY_RELOCK_POLICY, RelockPolicy.AFTER_10_MINUTES.name)
        return RelockPolicy.entries.firstOrNull { it.name == raw } ?: RelockPolicy.AFTER_10_MINUTES
    }

    companion object {
        private const val PREFS_NAME = "appshield_prefs"
        private const val KEY_BLOCKED_PACKAGES = "blocked_packages"
        private const val KEY_EASY_BLOCKED_PACKAGES = "easy_blocked_packages"
        private const val KEY_ANTI_UNINSTALL = "anti_uninstall_enabled"
        private const val KEY_STRICT_SETTINGS = "strict_settings_lock"
        private const val KEY_HIDE_FROM_RECENTS = "hide_from_recents"
        private const val KEY_PERMANENT_HARD_LOCK = "permanent_hard_lock"
        private const val KEY_RELOCK_POLICY = "relock_policy"
        private const val KEY_MIGRATED_10M_DEFAULT = "migrated_10m_default"
    }
}
