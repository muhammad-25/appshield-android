package com.appblocker.shield.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.appblocker.shield.R
import com.appblocker.shield.data.ChangePasswordResult
import com.appblocker.shield.data.PasswordManager
import com.appblocker.shield.data.PasswordTier
import com.appblocker.shield.data.RelockPolicy
import com.appblocker.shield.data.VerificationResult
import com.appblocker.shield.ui.components.PasswordTextField
import com.appblocker.shield.ui.components.SetEasyPasswordDialog
import com.appblocker.shield.ui.components.SetUninstallPasswordDialog
import com.appblocker.shield.ui.components.VerifyUninstallPasswordDialog
import com.appblocker.shield.ui.theme.AmberWarning
import com.appblocker.shield.ui.theme.CrimsonError
import com.appblocker.shield.ui.theme.EmeraldSuccess
import com.appblocker.shield.update.UpdateInfo

@Composable
fun SettingsScreen(
    passwordManager: PasswordManager,
    relockPolicy: RelockPolicy,
    strictSettingsLock: Boolean,
    antiUninstallEnabled: Boolean,
    hideFromRecents: Boolean = true,
    permanentHardLock: Boolean = false,
    onEnablePermanentHardLock: () -> Unit = {},
    hasEasyPassword: Boolean = false,
    onEasyPasswordChanged: () -> Unit = {},
    hasUninstallPassword: Boolean = false,
    onUninstallPasswordChanged: () -> Unit = {},
    currentVersion: String = "1.0.0",
    isCheckingUpdate: Boolean = false,
    updateStatusMessage: String? = null,
    availableUpdate: UpdateInfo? = null,
    onCheckForUpdate: () -> Unit = {},
    onOpenUpdateDialog: () -> Unit = {},
    onSelectRelockPolicy: (RelockPolicy) -> Unit,
    onToggleStrictSettingsLock: (Boolean) -> Unit,
    onToggleHideFromRecents: (Boolean) -> Unit = {}
) {
    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var showEasyPasswordDialog by remember { mutableStateOf(false) }
    var showUninstallPasswordDialog by remember { mutableStateOf(false) }
    var showDisableStrictModeDialog by remember { mutableStateOf(false) }
    var showPermanentHardLockDialog by remember { mutableStateOf(false) }
    var hardStatusMessage by remember { mutableStateOf<String?>(null) }
    var easyStatusMessage by remember { mutableStateOf<String?>(null) }
    var uninstallStatusMessage by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Keamanan Password",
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
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                hardStatusMessage = null
                                showChangePasswordDialog = true
                            }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_key),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Password Sulit (Utama)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = hardStatusMessage
                                    ?: "Untuk membuka AppShield dan aplikasi kategori Sulit.",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (hardStatusMessage != null) {
                                    EmeraldSuccess
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                easyStatusMessage = null
                                showEasyPasswordDialog = true
                            }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_key),
                            contentDescription = null,
                            tint = if (hasEasyPassword) EmeraldSuccess else AmberWarning
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Password Mudah",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = when {
                                    easyStatusMessage != null -> easyStatusMessage!!
                                    hasEasyPassword -> "Sudah diatur · Untuk membuka AppShield dan aplikasi kategori Mudah."
                                    else -> "Belum diatur · Ketuk untuk membuat (wajib verifikasi Password Sulit)."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = when {
                                    easyStatusMessage != null -> EmeraldSuccess
                                    hasEasyPassword -> EmeraldSuccess
                                    else -> AmberWarning
                                }
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                uninstallStatusMessage = null
                                showUninstallPasswordDialog = true
                            }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_shield),
                            contentDescription = null,
                            tint = if (hasUninstallPassword) CrimsonError else AmberWarning
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Password Hapus (Anti-Uninstall)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = when {
                                    uninstallStatusMessage != null -> uninstallStatusMessage!!
                                    hasUninstallPassword -> "Sudah diatur · Khusus layar Uninstall, Strict Mode & mematikan Anti-Uninstall."
                                    else -> "Belum diatur · Saat ini memakai Password Sulit. Ketuk untuk membuat password khusus."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = when {
                                    uninstallStatusMessage != null -> EmeraldSuccess
                                    hasUninstallPassword -> EmeraldSuccess
                                    else -> AmberWarning
                                }
                            )
                        }
                    }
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Kunci Permanen Kategori Sulit",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (permanentHardLock) {
                                "Aktif Permanen · Pengaturan ini tidak dapat dimatikan. Semua aplikasi di Password Sulit tidak bisa lagi dihapus blokirnya atau dipindahkan ke Password Mudah."
                            } else {
                                "Jika diaktifkan, semua aplikasi yang diatur ke Password Sulit tidak dapat lagi dihapus blokirnya atau dipindahkan ke Password Mudah."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (permanentHardLock) {
                                EmeraldSuccess
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = permanentHardLock,
                        enabled = !permanentHardLock,
                        onCheckedChange = { enabled ->
                            if (enabled && !permanentHardLock) {
                                showPermanentHardLockDialog = true
                            }
                        }
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Aturan Kunci Ulang (Relock Policy)",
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
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    RelockPolicy.entries.forEachIndexed { index, policy ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectRelockPolicy(policy) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = policy == relockPolicy,
                                onClick = { onSelectRelockPolicy(policy) }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = policy.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = policy.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (index < RelockPolicy.entries.lastIndex) {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Mode Proteksi Pengaturan",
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
                            text = "Strict Mode: Kunci Seluruh Settings",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (strictSettingsLock) {
                                "Seluruh menu Pengaturan HP dan dialog Uninstall terkunci password."
                            } else {
                                "Mengunci dialog Uninstall / Package Installer dengan password."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = strictSettingsLock,
                        enabled = antiUninstallEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                onToggleStrictSettingsLock(true)
                            } else {
                                showDisableStrictModeDialog = true
                            }
                        }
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sembunyikan dari Recent Apps",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Mencegah AppShield ikut tertutup saat Anda menghapus atau membersihkan Recent Apps.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = hideFromRecents,
                        onCheckedChange = onToggleHideFromRecents
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Pembaruan Aplikasi",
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
                            text = "Versi saat ini: v$currentVersion",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = when {
                                isCheckingUpdate -> "Memeriksa pembaruan di GitHub..."
                                availableUpdate != null -> "Versi baru v${availableUpdate.versionName} tersedia!"
                                updateStatusMessage != null -> updateStatusMessage
                                else -> "Periksa dan pasang pembaruan langsung dari dalam aplikasi."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (availableUpdate != null) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    when {
                        isCheckingUpdate -> {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.5.dp
                            )
                        }
                        availableUpdate != null -> {
                            Button(
                                onClick = onOpenUpdateDialog,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text("Perbarui")
                            }
                        }
                        else -> {
                            FilledTonalButton(
                                onClick = onCheckForUpdate,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text("Cek Update")
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Catatan Mode Bank-Friendly",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "AppShield versi Bank-Friendly tidak memakai AccessibilityService (tidak membaca isi layar), tidak memakai izin QUERY_ALL_PACKAGES, dan tidak memakai izin REQUEST_INSTALL_PACKAGES agar lebih aman berdampingan dengan aplikasi perbankan seperti myBCA. Aktifkan Strict Mode bila ingin mengunci seluruh menu Pengaturan HP.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showChangePasswordDialog) {
        ChangePasswordDialog(
            passwordManager = passwordManager,
            onDismiss = { showChangePasswordDialog = false },
            onPasswordChanged = {
                showChangePasswordDialog = false
                hardStatusMessage = "Password Sulit berhasil diperbarui."
            }
        )
    }

    if (showEasyPasswordDialog) {
        SetEasyPasswordDialog(
            passwordManager = passwordManager,
            isUpdating = hasEasyPassword,
            onDismiss = { showEasyPasswordDialog = false },
            onSaved = {
                showEasyPasswordDialog = false
                easyStatusMessage = if (hasEasyPassword) {
                    "Password Mudah berhasil diperbarui."
                } else {
                    "Password Mudah berhasil dibuat."
                }
                onEasyPasswordChanged()
            }
        )
    }

    if (showUninstallPasswordDialog) {
        SetUninstallPasswordDialog(
            passwordManager = passwordManager,
            isUpdating = hasUninstallPassword,
            onDismiss = { showUninstallPasswordDialog = false },
            onSaved = {
                showUninstallPasswordDialog = false
                uninstallStatusMessage = if (hasUninstallPassword) {
                    "Password Hapus berhasil diperbarui."
                } else {
                    "Password Hapus berhasil dibuat."
                }
                onUninstallPasswordChanged()
            }
        )
    }

    if (showDisableStrictModeDialog) {
        VerifyUninstallPasswordDialog(
            passwordManager = passwordManager,
            title = "Matikan Strict Mode?",
            description = "Masukkan ${if (hasUninstallPassword) "Password Hapus" else "Password Sulit"} untuk menonaktifkan penguncian seluruh Pengaturan HP.",
            confirmButtonText = "Matikan",
            onDismiss = { showDisableStrictModeDialog = false },
            onVerified = {
                showDisableStrictModeDialog = false
                onToggleStrictSettingsLock(false)
            }
        )
    }

    if (showPermanentHardLockDialog) {
        EnablePermanentHardLockDialog(
            passwordManager = passwordManager,
            onDismiss = { showPermanentHardLockDialog = false },
            onConfirmed = {
                showPermanentHardLockDialog = false
                onEnablePermanentHardLock()
            }
        )
    }
}

@Composable
private fun EnablePermanentHardLockDialog(
    passwordManager: PasswordManager,
    onDismiss: () -> Unit,
    onConfirmed: () -> Unit
) {
    var hardPassword by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun submit() {
        when (val result = passwordManager.verifyPassword(hardPassword, PasswordTier.HARD)) {
            VerificationResult.Success -> onConfirmed()
            is VerificationResult.WrongPassword -> {
                errorMessage = "Password Sulit salah. Sisa percobaan: ${result.attemptsRemaining}."
            }
            is VerificationResult.LockedOut -> {
                errorMessage = "Terlalu banyak percobaan salah. Tunggu ${result.remainingSeconds} detik."
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Aktifkan Kunci Permanen?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Pengaturan ini bersifat PERMANEN dan tidak dapat dimatikan kembali. Semua aplikasi yang sudah atau nantinya dimasukkan ke kategori Password Sulit tidak akan bisa lagi dihapus blokirnya (Off) atau dipindahkan ke Password Mudah.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                PasswordTextField(
                    value = hardPassword,
                    onValueChange = {
                        hardPassword = it
                        errorMessage = null
                    },
                    label = "Verifikasi Password Sulit",
                    isError = errorMessage != null,
                    supportingText = errorMessage,
                    imeAction = ImeAction.Done,
                    onImeAction = { submit() }
                )
            }
        },
        confirmButton = {
            Button(onClick = { submit() }) {
                Text("Aktifkan Permanen")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

@Composable
private fun ChangePasswordDialog(
    passwordManager: PasswordManager,
    onDismiss: () -> Unit,
    onPasswordChanged: () -> Unit
) {
    var oldPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun submit() {
        if (newPassword != confirmPassword) {
            errorMessage = "Konfirmasi password baru tidak cocok."
            return
        }
        when (val result = passwordManager.changePassword(oldPassword, newPassword)) {
            ChangePasswordResult.Success -> onPasswordChanged()
            is ChangePasswordResult.Error -> errorMessage = result.message
            is ChangePasswordResult.LockedOut -> {
                errorMessage = "Terlalu banyak percobaan salah. Tunggu ${result.remainingSeconds} detik."
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ubah Password Sulit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PasswordTextField(
                    value = oldPassword,
                    onValueChange = {
                        oldPassword = it
                        errorMessage = null
                    },
                    label = "Password Sulit Lama",
                    imeAction = ImeAction.Next
                )
                PasswordTextField(
                    value = newPassword,
                    onValueChange = {
                        newPassword = it
                        errorMessage = null
                    },
                    label = "Password Sulit Baru",
                    imeAction = ImeAction.Next
                )
                PasswordTextField(
                    value = confirmPassword,
                    onValueChange = {
                        confirmPassword = it
                        errorMessage = null
                    },
                    label = "Konfirmasi Password Sulit",
                    isError = errorMessage != null,
                    supportingText = errorMessage,
                    imeAction = ImeAction.Done,
                    onImeAction = { submit() }
                )
            }
        },
        confirmButton = {
            Button(onClick = { submit() }) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
