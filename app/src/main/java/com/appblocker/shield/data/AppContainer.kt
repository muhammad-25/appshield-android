package com.appblocker.shield.data

import android.content.Context
import com.appblocker.shield.service.OverlayLockController
import com.appblocker.shield.update.AppUpdateManager

class AppContainer private constructor(context: Context) {
    private val appContext = context.applicationContext

    val passwordManager = PasswordManager(SharedPreferencesPasswordStorage(appContext))
    val preferencesRepository = PreferencesRepository(appContext)
    val unlockSessionManager = UnlockSessionManager()
    val installedAppsRepository = InstalledAppsRepository(appContext)
    val appUpdateManager = AppUpdateManager(appContext)
    val overlayLockController = OverlayLockController(appContext)

    companion object {
        @Volatile
        private var instance: AppContainer? = null

        fun get(context: Context): AppContainer {
            return instance ?: synchronized(this) {
                instance ?: AppContainer(context.applicationContext).also { instance = it }
            }
        }
    }
}
