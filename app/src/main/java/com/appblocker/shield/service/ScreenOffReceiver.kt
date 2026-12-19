package com.appblocker.shield.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.appblocker.shield.data.AppContainer

class ScreenOffReceiver(
    private val onScreenOff: () -> Unit = {}
) : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_SCREEN_OFF) {
            AppContainer.get(context).unlockSessionManager.lockAll()
            onScreenOff()
        }
    }
}
