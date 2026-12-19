package com.appblocker.shield.service

import android.app.AppOpsManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import android.text.TextUtils

data class ProtectionStatus(
    val accessibilityEnabled: Boolean,
    val overlayEnabled: Boolean,
    val deviceAdminActive: Boolean,
    val batteryOptimizationIgnored: Boolean = false,
    val usageAccessEnabled: Boolean = false,
    val accessibilityAlive: Boolean = false,
    val foregroundServiceAlive: Boolean = false
) {
    val totalCount: Int
        get() = 5

    val allGranted: Boolean
        get() = accessibilityEnabled &&
            overlayEnabled &&
            deviceAdminActive &&
            batteryOptimizationIgnored &&
            usageAccessEnabled

    val grantedCount: Int
        get() = listOf(
            accessibilityEnabled,
            overlayEnabled,
            deviceAdminActive,
            batteryOptimizationIgnored,
            usageAccessEnabled
        ).count { it }

    val engineActive: Boolean
        get() = foregroundServiceAlive || accessibilityAlive
}

object PermissionStatusHelper {
    fun getStatus(context: Context): ProtectionStatus {
        return ProtectionStatus(
            accessibilityEnabled = isAccessibilityServiceEnabled(context),
            overlayEnabled = Settings.canDrawOverlays(context),
            deviceAdminActive = BlockerDeviceAdminReceiver.isAdminActive(context),
            batteryOptimizationIgnored = isIgnoringBatteryOptimizations(context),
            usageAccessEnabled = hasUsageStatsPermission(context),
            accessibilityAlive = AppBlockerAccessibilityService.isConnected,
            foregroundServiceAlive = ProtectionForegroundService.isRunning
        )
    }

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        val expectedComponent = ComponentName(
            context.applicationContext,
            AppBlockerAccessibilityService::class.java
        )
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabledServices)
        while (splitter.hasNext()) {
            val componentNameString = splitter.next()
            val enabledComponent = ComponentName.unflattenFromString(componentNameString)
            if (enabledComponent == expectedComponent) {
                return true
            }
        }
        return false
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            ?: return false
        return powerManager.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun hasUsageStatsPermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
            ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun buildAccessibilitySettingsIntent(): Intent {
        return Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
    }

    fun buildOverlayPermissionIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        )
    }

    fun buildDeviceAdminIntent(context: Context): Intent {
        return Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(
                DevicePolicyManager.EXTRA_DEVICE_ADMIN,
                BlockerDeviceAdminReceiver.getComponentName(context)
            )
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Aktifkan Device Administrator agar AppShield tidak bisa dihapus langsung tanpa password."
            )
        }
    }

    fun buildBatteryOptimizationIntent(context: Context): Intent {
        val directIntent = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}")
        )
        return if (directIntent.resolveActivity(context.packageManager) != null) {
            directIntent
        } else {
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        }
    }

    fun buildUsageAccessSettingsIntent(): Intent {
        return Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
    }
}
