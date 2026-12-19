package com.appblocker.shield.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.appblocker.shield.data.AppContainer

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_LOCKED_BOOT_COMPLETED
        ) {
            val container = AppContainer.get(context)
            container.unlockSessionManager.lockAll()
            if (container.passwordManager.hasPassword() &&
                (PermissionStatusHelper.isAccessibilityServiceEnabled(context) ||
                    PermissionStatusHelper.hasUsageStatsPermission(context))
            ) {
                ProtectionForegroundService.start(context)
            }
        }
    }
}
