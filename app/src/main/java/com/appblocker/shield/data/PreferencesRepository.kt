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

    private val _blockedPackages = MutableStateFlow(loadBlockedPackages())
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

    private val _relockPolicy = MutableStateFlow(loadRelockPolicy())
    val relockPolicy: StateFlow<RelockPolicy> = _relockPolicy.asStateFlow()

    fun toggleAppBlocked(packageName: String) {
        val current = _blockedPackages.value
        setAppBlocked(packageName, packageName !in current)
    }

    fun setAppBlocked(packageName: String, blocked: Boolean) {
        val updated = _blockedPackages.value.toMutableSet()
        if (blocked) {
            updated.add(packageName)
        } else {
            updated.remove(packageName)
        }
        val immutable = updated.toSet()
        prefs.edit().putStringSet(KEY_BLOCKED_PACKAGES, HashSet(immutable)).apply()
        _blockedPackages.value = immutable
    }

    fun isAppBlocked(packageName: String): Boolean {
        return packageName in _blockedPackages.value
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

    private fun loadBlockedPackages(): Set<String> {
        return prefs.getStringSet(KEY_BLOCKED_PACKAGES, emptySet())?.toSet() ?: emptySet()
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
        private const val KEY_ANTI_UNINSTALL = "anti_uninstall_enabled"
        private const val KEY_STRICT_SETTINGS = "strict_settings_lock"
        private const val KEY_HIDE_FROM_RECENTS = "hide_from_recents"
        private const val KEY_RELOCK_POLICY = "relock_policy"
        private const val KEY_MIGRATED_10M_DEFAULT = "migrated_10m_default"
    }
}
