package com.appblocker.shield.service

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.view.inputmethod.InputMethodManager
import androidx.core.app.NotificationCompat
import com.appblocker.shield.MainActivity
import com.appblocker.shield.R
import com.appblocker.shield.data.AppContainer
import com.appblocker.shield.data.PasswordTier
import com.appblocker.shield.data.UnlockSessionManager
import com.appblocker.shield.ui.lockscreen.LockScreenActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Bank-Friendly foreground blocking engine powered by UsageStatsManager.
 * Does NOT use AccessibilityService or read screen contents, keeping banking apps
 * like myBCA happy while still enforcing password locks and reinstall protection.
 */
class ProtectionForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val foregroundDetector = ForegroundAppDetector()

    private var packageAddedReceiver: BroadcastReceiver? = null
    private var screenOffReceiver: ScreenOffReceiver? = null
    private var explicitStopRequested = false

    private var lastLaunchedTarget: String? = null
    private var lastLaunchTimeMs: Long = 0L

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        explicitStopRequested = false
        createNotificationChannel()
        startInForeground()
        registerPackageAddedReceiver()
        registerScreenOffReceiver()
        startDetectorLoop()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        isRunning = true
        explicitStopRequested = false
        startInForeground()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (shouldKeepAlive(applicationContext)) {
            scheduleRestart(applicationContext)
            start(applicationContext)
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        unregisterPackageAddedReceiver()
        unregisterScreenOffReceiver()
        isRunning = false

        if (!explicitStopRequested && shouldKeepAlive(applicationContext)) {
            scheduleRestart(applicationContext)
        }
        super.onDestroy()
    }

    private fun shouldKeepAlive(context: Context): Boolean {
        val container = AppContainer.get(context)
        return container.passwordManager.hasPassword() &&
            PermissionStatusHelper.hasUsageStatsPermission(context)
    }

    private fun startDetectorLoop() {
        serviceScope.launch {
            val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
            while (isActive) {
                delay(POLL_INTERVAL_MS)
                runCatching {
                    checkForegroundWithUsageStats(powerManager)
                }
            }
        }
    }

    private fun checkForegroundWithUsageStats(powerManager: PowerManager?) {
        if (powerManager?.isInteractive == false) return
        if (!PermissionStatusHelper.hasUsageStatsPermission(this)) return

        val container = AppContainer.get(this)
        if (!container.passwordManager.hasPassword()) return
        if (LockScreenActivity.isLockScreenVisible) return
        if (container.overlayLockController.isShowing) return

        val pkg = foregroundDetector.getForegroundPackage(this) ?: return
        if (pkg == packageName || isIgnoredSystemOrImePackage(pkg)) return

        val prefs = container.preferencesRepository
        val sessionManager = container.unlockSessionManager
        val policy = prefs.relockPolicy.value
        val isProtectedSystemPkg = pkg in PROTECTED_SYSTEM_PACKAGES

        sessionManager.onForegroundAppChanged(
            newPackage = pkg,
            policy = policy,
            isProtectedSystemPackage = isProtectedSystemPkg
        )

        val lockTier = prefs.getLockTier(pkg)
        if (lockTier != null) {
            if (!sessionManager.isUnlocked(pkg, policy)) {
                val effectiveTier = if (lockTier == PasswordTier.EASY &&
                    !container.passwordManager.hasEasyPassword()
                ) {
                    PasswordTier.HARD
                } else {
                    lockTier
                }
                triggerLock(pkg, isSettingsGuard = false, passwordTier = effectiveTier)
            }
            return
        }

        if (prefs.antiUninstallEnabled.value && isProtectedSystemPkg) {
            if (sessionManager.isUnlocked(UnlockSessionManager.SETTINGS_GUARD_KEY, policy)) {
                return
            }
            val shouldGuard = prefs.strictSettingsLock.value ||
                pkg.contains("packageinstaller", ignoreCase = true)
            if (shouldGuard) {
                val guardTier = if (container.passwordManager.hasUninstallPassword()) {
                    PasswordTier.UNINSTALL
                } else {
                    PasswordTier.HARD
                }
                triggerLock(pkg, isSettingsGuard = true, passwordTier = guardTier)
            }
        }
    }

    private fun triggerLock(
        targetPackage: String,
        isSettingsGuard: Boolean,
        passwordTier: PasswordTier
    ) {
        val now = System.currentTimeMillis()
        val targetKey = if (isSettingsGuard) UnlockSessionManager.SETTINGS_GUARD_KEY else targetPackage
        if (targetKey == lastLaunchedTarget && now - lastLaunchTimeMs < LOCK_DEBOUNCE_MS) {
            return
        }
        lastLaunchedTarget = targetKey
        lastLaunchTimeMs = now

        val container = AppContainer.get(this)
        val shown = container.overlayLockController.show(
            targetPackage = targetPackage,
            isSettingsGuard = isSettingsGuard,
            passwordTier = passwordTier,
            onGoHome = { goHome() }
        )
        if (!shown) {
            val intent = Intent(this, LockScreenActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                )
                putExtra(LockScreenActivity.EXTRA_TARGET_PACKAGE, targetPackage)
                putExtra(LockScreenActivity.EXTRA_IS_SETTINGS_GUARD, isSettingsGuard)
                putExtra(LockScreenActivity.EXTRA_PASSWORD_TIER, passwordTier.name)
            }
            runCatching { startActivity(intent) }.onFailure { goHome() }
        }
    }

    private fun goHome() {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching { startActivity(homeIntent) }
    }

    private fun isIgnoredSystemOrImePackage(packageName: String): Boolean {
        if (packageName in IGNORED_PACKAGES) return true
        val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager ?: return false
        return runCatching {
            imm.enabledInputMethodList.any { it.packageName == packageName }
        }.getOrDefault(false)
    }

    private fun startInForeground() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(): Notification {
        val blockedCount = AppContainer.get(this).preferencesRepository.blockedPackages.value.size
        val contentText = if (blockedCount > 0) {
            "Mode Bank-Friendly aktif · Melindungi $blockedCount aplikasi."
        } else {
            "Mode Bank-Friendly aktif di latar belakang."
        }

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle("AppShield Aktif")
            .setContentText(contentText)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Proteksi Latar Belakang",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Menjaga pemblokiran aplikasi AppShield tetap berjalan aktif."
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun registerPackageAddedReceiver() {
        if (packageAddedReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent?) {
                if (intent?.action != Intent.ACTION_PACKAGE_ADDED) return
                val pkg = intent.data?.schemeSpecificPart ?: return
                AppContainer.get(context).unlockSessionManager.revokeUnlock(pkg)
            }
        }
        val filter = IntentFilter(Intent.ACTION_PACKAGE_ADDED).apply {
            addDataScheme("package")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(receiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(receiver, filter)
        }
        packageAddedReceiver = receiver
    }

    private fun unregisterPackageAddedReceiver() {
        packageAddedReceiver?.let {
            runCatching { unregisterReceiver(it) }
            packageAddedReceiver = null
        }
    }

    private fun registerScreenOffReceiver() {
        if (screenOffReceiver != null) return
        val receiver = ScreenOffReceiver {
            foregroundDetector.reset()
            AppContainer.get(this).overlayLockController.dismiss()
        }
        val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(receiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(receiver, filter)
        }
        screenOffReceiver = receiver
    }

    private fun unregisterScreenOffReceiver() {
        screenOffReceiver?.let {
            runCatching { unregisterReceiver(it) }
            screenOffReceiver = null
        }
    }

    companion object {
        private const val CHANNEL_ID = "appshield_protection_channel"
        private const val NOTIFICATION_ID = 1001
        private const val RESTART_REQUEST_CODE = 2001
        private const val POLL_INTERVAL_MS = 350L
        private const val LOCK_DEBOUNCE_MS = 400L
        private const val RESTART_DELAY_MS = 1000L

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

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context) {
            val appContext = context.applicationContext
            val intent = Intent(appContext, ProtectionForegroundService::class.java)
            runCatching {
                appContext.startForegroundService(intent)
            }
        }

        fun scheduleRestart(context: Context) {
            val appContext = context.applicationContext
            val alarmManager =
                appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val restartIntent = Intent(appContext, ServiceRestartReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                appContext,
                RESTART_REQUEST_CODE,
                restartIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val triggerAt = SystemClock.elapsedRealtime() + RESTART_DELAY_MS
            runCatching {
                alarmManager.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pendingIntent)
            }
        }

        fun stop(context: Context) {
            val appContext = context.applicationContext
            val intent = Intent(appContext, ProtectionForegroundService::class.java)
            runCatching {
                appContext.stopService(intent)
            }
        }
    }
}
