package com.appblocker.shield.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.appblocker.shield.data.AppContainer

class ServiceRestartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val container = AppContainer.get(context)
        if (container.passwordManager.hasPassword()) {
            ProtectionForegroundService.start(context)
        }
    }
}
