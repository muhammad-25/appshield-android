package com.appblocker.shield.service

import android.app.AppOpsManager
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings

data class ProtectionStatus(
    val usageAccessEnabled: Boolean,
    val overlayEnabled: Boolean,
    val batteryOptimizationIgnored: Boolean,
    val deviceAdminActive: Boolean,
    val foregroundServiceAlive: Boolean = false
) {
    val totalCount: Int
        get() = 4

    val allGranted: Boolean
        get() = usageAccessEnabled &&
            overlayEnabled &&
            batteryOptimizationIgnored &&
            deviceAdminActive

    val grantedCount: Int
        get() = listOf(
            usageAccessEnabled,
            overlayEnabled,
            batteryOptimizationIgnored,
            deviceAdminActive
        ).count { it }

    val engineActive: Boolean
        get() = foregroundServiceAlive && usageAccessEnabled
}

object PermissionStatusHelper {
    fun getStatus(context: Context): ProtectionStatus {
        return ProtectionStatus(
            usageAccessEnabled = hasUsageStatsPermission(context),
            overlayEnabled = Settings.canDrawOverlays(context),
            batteryOptimizationIgnored = isIgnoringBatteryOptimizations(context),
            deviceAdminActive = BlockerDeviceAdminReceiver.isAdminActive(context),
            foregroundServiceAlive = ProtectionForegroundService.isRunning
        )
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
            @Suppress("DEPRECATION")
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

    fun buildUsageAccessSettingsIntent(): Intent {
        return Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
    }

    fun buildOverlayPermissionIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        )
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
}
