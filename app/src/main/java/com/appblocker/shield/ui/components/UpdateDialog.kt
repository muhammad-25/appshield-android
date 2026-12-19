package com.appblocker.shield.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.appblocker.shield.update.UpdateInfo
import java.io.File
import java.util.Locale

@Composable
fun UpdateDialog(
    currentVersion: String,
    updateInfo: UpdateInfo,
    isDownloading: Boolean,
    downloadProgress: Int,
    downloadedFile: File?,
    errorMessage: String?,
    needsInstallPermission: Boolean,
    onStartDownload: () -> Unit,
    onInstallNow: (File) -> Unit,
    onGrantInstallPermission: () -> Unit,
    onDismiss: () -> Unit
) {
    val sizeLabel = if (updateInfo.apkSizeBytes > 0L) {
        val mb = updateInfo.apkSizeBytes / (1024.0 * 1024.0)
        String.format(Locale.US, "%.1f MB", mb)
    } else {
        null
    }

    AlertDialog(
        onDismissRequest = { if (!isDownloading) onDismiss() },
        title = {
            Text(
                text = "Pembaruan Tersedia",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = buildString {
                        append("v$currentVersion → v${updateInfo.versionName}")
                        if (sizeLabel != null) append(" ($sizeLabel)")
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )

                if (updateInfo.releaseNotes.isNotBlank()) {
                    Text(
                        text = updateInfo.releaseNotes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = "Versi baru AppShield tersedia. Unduh dan pasang langsung untuk memperbarui tanpa menghapus data maupun password Anda.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (isDownloading) {
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { downloadProgress / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Mengunduh pembaruan... $downloadProgress%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (needsInstallPermission && downloadedFile != null) {
                    Text(
                        text = "APK selesai diunduh. Izinkan AppShield memasang aplikasi dari sumber ini untuk melanjutkan pembaruan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            when {
                isDownloading -> {
                    Button(onClick = {}, enabled = false) {
                        Text("Mengunduh...")
                    }
                }
                downloadedFile != null && needsInstallPermission -> {
                    Button(onClick = onGrantInstallPermission) {
                        Text("Izinkan & Pasang")
                    }
                }
                downloadedFile != null -> {
                    Button(onClick = { onInstallNow(downloadedFile) }) {
                        Text("Pasang Sekarang")
                    }
                }
                else -> {
                    Button(onClick = onStartDownload) {
                        Text("Unduh & Pasang")
                    }
                }
            }
        },
        dismissButton = {
            if (!isDownloading) {
                TextButton(onClick = onDismiss) {
                    Text("Nanti")
                }
            }
        }
    )
}
