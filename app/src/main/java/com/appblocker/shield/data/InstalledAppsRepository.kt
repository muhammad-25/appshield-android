package com.appblocker.shield.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable

data class InstalledAppInfo(
    val packageName: String,
    val appName: String,
    val isSystemApp: Boolean,
    val icon: Drawable?
)

class InstalledAppsRepository(context: Context) {
    private val appContext = context.applicationContext
    private val packageManager: PackageManager = appContext.packageManager

    fun loadLaunchableApps(): List<InstalledAppInfo> {
        val homePackages = getHomeLauncherPackages()
        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolvedList = packageManager.queryIntentActivities(launcherIntent, 0)

        val uniqueApps = linkedMapOf<String, InstalledAppInfo>()
        for (resolveInfo in resolvedList) {
            val activityInfo = resolveInfo.activityInfo ?: continue
            val pkg = activityInfo.packageName ?: continue
            if (pkg == appContext.packageName || pkg in homePackages) continue
            if (uniqueApps.containsKey(pkg)) continue

            val appName = runCatching {
                resolveInfo.loadLabel(packageManager).toString()
            }.getOrDefault(pkg).ifBlank { pkg }

            val isSystem = (activityInfo.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val icon = runCatching {
                resolveInfo.loadIcon(packageManager)
            }.getOrNull()

            uniqueApps[pkg] = InstalledAppInfo(
                packageName = pkg,
                appName = appName,
                isSystemApp = isSystem,
                icon = icon
            )
        }

        return uniqueApps.values.sortedBy { it.appName.lowercase() }
    }

    fun getAppName(packageName: String): String {
        return runCatching {
            val appInfo = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        }.getOrDefault(packageName)
    }

    fun getAppIcon(packageName: String): Drawable? {
        return runCatching {
            packageManager.getApplicationIcon(packageName)
        }.getOrNull()
    }

    private fun getHomeLauncherPackages(): Set<String> {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
        }
        return runCatching {
            packageManager.queryIntentActivities(homeIntent, 0)
                .mapNotNull { it.activityInfo?.packageName }
                .toSet()
        }.getOrDefault(emptySet())
    }
}
