package com.appblocker.shield.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.InputMethodManager
import com.appblocker.shield.data.AppContainer
import com.appblocker.shield.data.UnlockSessionManager
import com.appblocker.shield.ui.lockscreen.LockScreenActivity
import java.util.ArrayDeque

class AppBlockerAccessibilityService : AccessibilityService() {

    private lateinit var overlayLockController: OverlayLockController
    private val screenOffReceiver = ScreenOffReceiver {
        if (::overlayLockController.isInitialized) {
            overlayLockController.dismiss()
        }
    }
    private var receiverRegistered = false
    private var lastLaunchedTarget: String? = null
    private var lastLaunchTimeMs: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        if (!::overlayLockController.isInitialized) {
            overlayLockController = OverlayLockController(this)
        }
        if (!receiverRegistered) {
            val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(screenOffReceiver, filter, RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                registerReceiver(screenOffReceiver, filter)
            }
            receiverRegistered = true
        }
        if (AppContainer.get(this).passwordManager.hasPassword()) {
            ProtectionForegroundService.start(this)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val eventType = event.eventType
        if (eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
            eventType != AccessibilityEvent.TYPE_WINDOWS_CHANGED
        ) {
            return
        }

        val container = AppContainer.get(this)
        if (!container.passwordManager.hasPassword()) return

        // Keep foreground protection alive whenever Accessibility receives events
        if (!ProtectionForegroundService.isRunning) {
            ProtectionForegroundService.start(this)
        }

        if (isLockScreenVisible) return
        if (::overlayLockController.isInitialized && overlayLockController.isShowing) return

        val packageName = event.packageName?.toString()
            ?: rootInActiveWindow?.packageName?.toString()
            ?: return
        if (packageName == this.packageName) return
        if (isIgnoredSystemOrImePackage(packageName)) return

        val prefs = container.preferencesRepository
        val sessionManager = container.unlockSessionManager
        val policy = prefs.relockPolicy.value
        val isProtectedSystemPkg = packageName in PROTECTED_SYSTEM_PACKAGES

        if (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            sessionManager.onForegroundAppChanged(
                newPackage = packageName,
                policy = policy,
                isProtectedSystemPackage = isProtectedSystemPkg
            )
        }

        // 1. Check regular blocked apps
        if (prefs.isAppBlocked(packageName)) {
            if (!sessionManager.isUnlocked(packageName, policy)) {
                launchLockScreen(targetPackage = packageName, isSettingsGuard = false)
            }
            return
        }

        // 2. Check anti-uninstall Settings / Package Installer guard
        if (prefs.antiUninstallEnabled.value && isProtectedSystemPkg) {
            if (sessionManager.isUnlocked(UnlockSessionManager.SETTINGS_GUARD_KEY, policy)) {
                return
            }

            val shouldGuard = prefs.strictSettingsLock.value ||
                packageName.contains("packageinstaller", ignoreCase = true) ||
                containsSensitiveAntiUninstallContent(event, rootInActiveWindow)

            if (shouldGuard) {
                launchLockScreen(targetPackage = packageName, isSettingsGuard = true)
            }
        }
    }

    override fun onInterrupt() {
        // No-op
    }

    override fun onUnbind(intent: Intent?): Boolean {
        if (::overlayLockController.isInitialized) {
            overlayLockController.dismiss()
        }
        unregisterScreenOffReceiver()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (::overlayLockController.isInitialized) {
            overlayLockController.dismiss()
        }
        unregisterScreenOffReceiver()
        super.onDestroy()
    }

    private fun unregisterScreenOffReceiver() {
        if (receiverRegistered) {
            runCatching { unregisterReceiver(screenOffReceiver) }
            receiverRegistered = false
        }
    }

    private fun isIgnoredSystemOrImePackage(packageName: String): Boolean {
        if (packageName in IGNORED_PACKAGES) return true
        val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager ?: return false
        return runCatching {
            imm.enabledInputMethodList.any { it.packageName == packageName }
        }.getOrDefault(false)
    }

    private fun containsSensitiveAntiUninstallContent(
        event: AccessibilityEvent,
        root: AccessibilityNodeInfo?
    ): Boolean {
        val className = event.className?.toString()?.lowercase().orEmpty()
        if (SENSITIVE_KEYWORDS.any { className.contains(it) }) {
            return true
        }

        for (text in event.text) {
            val lower = text?.toString()?.lowercase().orEmpty()
            if (SENSITIVE_KEYWORDS.any { lower.contains(it) }) {
                return true
            }
        }

        if (root == null) return false

        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0

        while (queue.isNotEmpty() && visited < MAX_NODES_TO_SCAN) {
            val node = queue.removeFirst()
            visited++

            val nodeText = node.text?.toString()?.lowercase().orEmpty()
            val contentDesc = node.contentDescription?.toString()?.lowercase().orEmpty()

            if (SENSITIVE_KEYWORDS.any { nodeText.contains(it) || contentDesc.contains(it) }) {
                return true
            }

            val childCount = node.childCount
            for (i in 0 until childCount) {
                val child = node.getChild(i) ?: continue
                queue.add(child)
            }
        }
        return false
    }

    private fun launchLockScreen(targetPackage: String, isSettingsGuard: Boolean) {
        val now = System.currentTimeMillis()
        val targetKey = if (isSettingsGuard) UnlockSessionManager.SETTINGS_GUARD_KEY else targetPackage
        if (targetKey == lastLaunchedTarget && now - lastLaunchTimeMs < LAUNCH_DEBOUNCE_MS) {
            return
        }
        lastLaunchedTarget = targetKey
        lastLaunchTimeMs = now

        // Primary path: system overlay window (immune to background activity launch blocks)
        if (::overlayLockController.isInitialized) {
            val shownOverlay = overlayLockController.show(
                targetPackage = targetPackage,
                isSettingsGuard = isSettingsGuard,
                onGoHome = { goHome() }
            )
            if (shownOverlay) {
                return
            }
        }

        // Fallback path: standard LockScreenActivity (if overlay permission not granted)
        val intent = Intent(this, LockScreenActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
            )
            putExtra(EXTRA_TARGET_PACKAGE, targetPackage)
            putExtra(EXTRA_IS_SETTINGS_GUARD, isSettingsGuard)
        }
        runCatching { startActivity(intent) }.onFailure {
            goHome()
        }
    }

    private fun goHome() {
        performGlobalAction(GLOBAL_ACTION_HOME)
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching { startActivity(homeIntent) }
    }

    companion object {
        const val EXTRA_TARGET_PACKAGE = "extra_target_package"
        const val EXTRA_IS_SETTINGS_GUARD = "extra_is_settings_guard"

        private const val LAUNCH_DEBOUNCE_MS = 350L
        private const val MAX_NODES_TO_SCAN = 100

        @Volatile
        var isLockScreenVisible: Boolean = false

        private val IGNORED_PACKAGES = setOf(
            "com.android.systemui",
            "com.google.android.inputmethod.latin",
            "com.samsung.android.honeyboard",
            "com.touchtype.swiftkey"
        )

        val PROTECTED_SYSTEM_PACKAGES = setOf(
            "com.android.settings",
            "com.google.android.packageinstaller",
            "com.android.packageinstaller",
            "com.samsung.android.packageinstaller",
            "com.miui.securitycenter",
            "com.coloros.safecenter",
            "com.oplus.safecenter",
            "com.vivo.permissionmanager"
        )

        private val SENSITIVE_KEYWORDS = listOf(
            "appshield",
            "com.appblocker.shield",
            "device admin",
            "admin perangkat",
            "administrator perangkat",
            "deactivate",
            "nonaktifkan",
            "uninstall",
            "hapus instalan",
            "copot pemasangan",
            "force stop",
            "paksa berhenti",
            "accessibility",
            "aksesibilitas"
        )
    }
}
