package com.appblocker.shield.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.appblocker.shield.update.UpdateInfo
import java.util.Locale

@Composable
fun UpdateDialog(
    currentVersion: String,
    updateInfo: UpdateInfo,
    onDownloadInBrowser: () -> Unit,
    onDismiss: () -> Unit
) {
    val sizeLabel = if (updateInfo.apkSizeBytes > 0L) {
        val mb = updateInfo.apkSizeBytes / (1024.0 * 1024.0)
        String.format(Locale.US, "%.1f MB", mb)
    } else {
        null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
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

                Text(
                    text = if (updateInfo.releaseNotes.isNotBlank()) {
                        updateInfo.releaseNotes
                    } else {
                        "Versi baru AppShield tersedia. Unduh lewat browser dan pasang langsung untuk memperbarui tanpa menghapus data maupun password Anda."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "Demi kompatibilitas dengan aplikasi perbankan (seperti myBCA), pembaruan dibuka melalui browser tanpa izin install APK internal.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(onClick = onDownloadInBrowser) {
                Text("Unduh via Browser")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Nanti")
            }
        }
    )
}
