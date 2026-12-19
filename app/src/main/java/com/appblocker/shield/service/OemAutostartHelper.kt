package com.appblocker.shield.service

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

data class OemAutostartInfo(
    val intent: Intent,
    val deviceBrandLabel: String,
    val guidanceText: String
)

object OemAutostartHelper {

    fun resolve(context: Context): OemAutostartInfo {
        val manufacturer = Build.MANUFACTURER.orEmpty().lowercase()
        val brand = Build.BRAND.orEmpty().lowercase()
        val combined = "$manufacturer $brand"

        val (label, guidance, candidates) = when {
            combined.contains("infinix") || combined.contains("tecno") || combined.contains("itel") -> {
                Triple(
                    "Infinix / XOS",
                    "Buka Phone Master → Kotak Alat → Manajemen Mulai Otomatis (Auto-start), lalu aktifkan AppShield.",
                    listOf(
                        ComponentName(
                            "com.transsion.phonemaster",
                            "com.cyin.himgr.autostart.AutoStartActivity"
                        ),
                        ComponentName(
                            "com.transsion.phonemaster",
                            "com.transsion.phonemaster.autostart.AutoStartActivity"
                        ),
                        ComponentName(
                            "com.transsion.phonemaster",
                            "com.transsion.phonemaster.MainActivity"
                        ),
                        ComponentName(
                            "com.infinix.phonemaster",
                            "com.cyin.himgr.autostart.AutoStartActivity"
                        )
                    )
                )
            }
            combined.contains("xiaomi") || combined.contains("redmi") || combined.contains("poco") -> {
                Triple(
                    "Xiaomi / HyperOS",
                    "Aktifkan Mulai Otomatis (Autostart) dan izin jendela pop-up di latar belakang untuk AppShield.",
                    listOf(
                        ComponentName(
                            "com.miui.securitycenter",
                            "com.miui.permcenter.autostart.AutoStartManagementActivity"
                        )
                    )
                )
            }
            combined.contains("oppo") || combined.contains("realme") || combined.contains("oneplus") -> {
                Triple(
                    "OPPO / Realme",
                    "Aktifkan Izinkan Mulai Otomatis (Auto-launch) & Aktivitas Latar Belakang untuk AppShield.",
                    listOf(
                        ComponentName(
                            "com.coloros.safecenter",
                            "com.coloros.safecenter.permission.startup.StartupAppListActivity"
                        ),
                        ComponentName(
                            "com.oplus.safecenter",
                            "com.oplus.safecenter.permission.startup.StartupAppListActivity"
                        ),
                        ComponentName(
                            "com.coloros.safecenter",
                            "com.coloros.safecenter.startupapp.StartupAppListActivity"
                        )
                    )
                )
            }
            combined.contains("vivo") || combined.contains("iqoo") -> {
                Triple(
                    "Vivo / FuntouchOS",
                    "Aktifkan Mulai Otomatis (Autostart) & konsumsi daya latar belakang tinggi untuk AppShield.",
                    listOf(
                        ComponentName(
                            "com.vivo.permissionmanager",
                            "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"
                        ),
                        ComponentName(
                            "com.iqoo.secure",
                            "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"
                        )
                    )
                )
            }
            else -> {
                Triple(
                    "Sistem Android",
                    "Pastikan AppShield diizinkan berjalan di latar belakang pada halaman Info Aplikasi.",
                    emptyList()
                )
            }
        }

        val pm = context.packageManager
        for (component in candidates) {
            val intent = Intent().apply {
                this.component = component
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(pm) != null) {
                return OemAutostartInfo(
                    intent = intent,
                    deviceBrandLabel = label,
                    guidanceText = guidance
                )
            }
        }

        val fallbackIntent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return OemAutostartInfo(
            intent = fallbackIntent,
            deviceBrandLabel = label,
            guidanceText = guidance
        )
    }
}
