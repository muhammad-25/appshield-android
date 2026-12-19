package com.appblocker.shield.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.appblocker.shield.R
import com.appblocker.shield.service.ProtectionStatus
import com.appblocker.shield.ui.theme.AmberContainerLight
import com.appblocker.shield.ui.theme.AmberWarning
import com.appblocker.shield.ui.theme.EmeraldContainerLight
import com.appblocker.shield.ui.theme.EmeraldSuccess
import com.appblocker.shield.update.UpdateInfo

@Composable
fun DashboardScreen(
    protectionStatus: ProtectionStatus,
    blockedCount: Int,
    antiUninstallEnabled: Boolean,
    availableUpdate: UpdateInfo? = null,
    oemBrandLabel: String = "Sistem Android",
    oemAutostartGuidance: String = "",
    onOpenUpdateDialog: () -> Unit = {},
    onToggleAntiUninstall: (Boolean) -> Unit,
    onEnableAccessibility: () -> Unit,
    onEnableOverlay: () -> Unit,
    onEnableDeviceAdmin: () -> Unit,
    onEnableBatteryOptimization: () -> Unit = {},
    onEnableUsageAccess: () -> Unit = {},
    onOpenOemAutostart: () -> Unit = {},
    onOpenAppList: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (availableUpdate != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pembaruan Tersedia (v${availableUpdate.versionName})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Perbarui langsung tanpa menghapus data atau password.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onOpenUpdateDialog,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text("Perbarui")
                        }
                    }
                }
            }
        }

        item {
            StatusHeroCard(protectionStatus = protectionStatus)
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Izin Proteksi Wajib (${protectionStatus.grantedCount}/${protectionStatus.totalCount})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        item {
            PermissionCard(
                title = "Accessibility Service",
                description = "Mendeteksi aplikasi yang dibuka dan memantau halaman Pengaturan/Uninstall.",
                granted = protectionStatus.accessibilityEnabled,
                buttonText = "Aktifkan",
                onAction = onEnableAccessibility
            )
        }

        item {
            PermissionCard(
                title = "Tampil di Atas Aplikasi Lain",
                description = "Membantu layar kunci muncul dengan cepat saat aplikasi target dibuka.",
                granted = protectionStatus.overlayEnabled,
                buttonText = "Izinkan",
                onAction = onEnableOverlay
            )
        }

        item {
            PermissionCard(
                title = "Device Administrator",
                description = "Mencegah AppShield dihapus langsung dari layar utama atau menu aplikasi.",
                granted = protectionStatus.deviceAdminActive,
                buttonText = "Aktifkan",
                onAction = onEnableDeviceAdmin
            )
        }

        item {
            PermissionCard(
                title = "Abaikan Penghemat Baterai",
                description = "Menjaga AppShield tetap berjalan di latar belakang meski aplikasi ditutup atau di-swipe dari Recent Apps.",
                granted = protectionStatus.batteryOptimizationIgnored,
                buttonText = "Atur",
                onAction = onEnableBatteryOptimization
            )
        }

        item {
            PermissionCard(
                title = "Akses Penggunaan (Dual-Engine)",
                description = "Tetap mendeteksi & memblokir aplikasi (seperti TikTok) meski sistem HP menidurkan Accessibility di latar belakang.",
                granted = protectionStatus.usageAccessEnabled,
                buttonText = "Aktifkan",
                onAction = onEnableUsageAccess
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Autostart ($oemBrandLabel)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = oemAutostartGuidance.ifBlank {
                                "Izinkan AppShield berjalan otomatis di latar belakang pada pengaturan pabrikan HP."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    FilledTonalButton(
                        onClick = onOpenOemAutostart,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text("Buka")
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Kontrol Cepat",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Proteksi Anti-Uninstall",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Kunci halaman Info Aplikasi, Device Admin, Aksesibilitas, dan dialog Uninstall dengan password.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = antiUninstallEnabled,
                        onCheckedChange = onToggleAntiUninstall
                    )
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_apps),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$blockedCount Aplikasi Diblokir",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Pilih aplikasi yang wajib memakai password.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(
                        onClick = onOpenAppList,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Kelola")
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusHeroCard(protectionStatus: ProtectionStatus) {
    val allOk = protectionStatus.allGranted
    val containerColor = if (allOk) {
        MaterialTheme.colorScheme.primary
    } else {
        AmberWarning
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_shield),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (allOk) "Proteksi Aktif Penuh" else "Proteksi Belum Lengkap",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (allOk) {
                        "Semua izin wajib aktif. Aplikasi terpilih dan pengaturan sensitif terlindungi password."
                    } else {
                        "Aktifkan ${protectionStatus.totalCount - protectionStatus.grantedCount} izin lagi agar pemblokiran dan anti-uninstall berjalan maksimal."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.92f)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (protectionStatus.engineActive) {
                        "Mesin pemblokir: Aktif di latar belakang"
                    } else {
                        "Mesin pemblokir: Belum aktif"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.95f)
                )
            }
        }
    }
}

@Composable
private fun PermissionCard(
    title: String,
    description: String,
    granted: Boolean,
    buttonText: String,
    onAction: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (granted) EmeraldContainerLight else AmberContainerLight),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (granted) Icons.Default.Check else Icons.Default.Warning,
                    contentDescription = null,
                    tint = if (granted) EmeraldSuccess else AmberWarning,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (granted) "Aktif" else "Belum Aktif",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (granted) EmeraldSuccess else AmberWarning
                )
            }
            if (!granted) {
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Text(buttonText, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
