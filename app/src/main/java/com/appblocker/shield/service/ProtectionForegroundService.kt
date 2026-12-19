package com.appblocker.shield.service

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
import androidx.core.app.NotificationCompat
import com.appblocker.shield.MainActivity
import com.appblocker.shield.R
import com.appblocker.shield.data.AppContainer

/**
 * Keeps AppShield alive in the background even when the user closes or swipes away
 * the main UI from Recent Apps, preventing aggressive OS process killing.
 */
class ProtectionForegroundService : Service() {

    private var packageAddedReceiver: BroadcastReceiver? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        createNotificationChannel()
        startInForeground()
        registerPackageAddedReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        isRunning = true
        startInForeground()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        unregisterPackageAddedReceiver()
        isRunning = false
        super.onDestroy()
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
            "Melindungi $blockedCount aplikasi & proteksi anti-uninstall."
        } else {
            "Proteksi anti-uninstall berjalan di latar belakang."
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
                // Clear any previous temporary unlock session when a blocked app is reinstalled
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

    companion object {
        private const val CHANNEL_ID = "appshield_protection_channel"
        private const val NOTIFICATION_ID = 1001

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

        fun stop(context: Context) {
            val appContext = context.applicationContext
            val intent = Intent(appContext, ProtectionForegroundService::class.java)
            runCatching {
                appContext.stopService(intent)
            }
        }
    }
}
