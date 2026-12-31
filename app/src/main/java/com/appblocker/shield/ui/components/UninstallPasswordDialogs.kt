package com.appblocker.shield.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.appblocker.shield.data.ChangePasswordResult
import com.appblocker.shield.data.PasswordManager
import com.appblocker.shield.data.PasswordTier
import com.appblocker.shield.data.VerificationResult

@Composable
fun SetUninstallPasswordDialog(
    passwordManager: PasswordManager,
    isUpdating: Boolean,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    var verificationPassword by remember { mutableStateOf("") }
    var newUninstallPassword by remember { mutableStateOf("") }
    var confirmUninstallPassword by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun submit() {
        if (newUninstallPassword != confirmUninstallPassword) {
            errorMessage = "Konfirmasi Password Hapus tidak cocok."
            return
        }
        when (
            val result = passwordManager.setOrChangeUninstallPassword(
                verificationPassword,
                newUninstallPassword
            )
        ) {
            ChangePasswordResult.Success -> onSaved()
            is ChangePasswordResult.Error -> errorMessage = result.message
            is ChangePasswordResult.LockedOut -> {
                errorMessage = "Terlalu banyak percobaan salah. Tunggu ${result.remainingSeconds} detik."
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isUpdating) "Ubah Password Hapus" else "Atur Password Hapus") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isUpdating) {
                        "Verifikasi Password Hapus lama terlebih dahulu. Password Hapus baru wajib berbeda dari Password Mudah & Password Sulit."
                    } else {
                        "Verifikasi Password Sulit terlebih dahulu. Password Hapus wajib berbeda dari Password Mudah & Password Sulit (minimal 6 karakter, huruf & angka)."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                PasswordTextField(
                    value = verificationPassword,
                    onValueChange = {
                        verificationPassword = it
                        errorMessage = null
                    },
                    label = if (isUpdating) "Password Hapus Lama" else "Password Sulit (Verifikasi)",
                    imeAction = ImeAction.Next
                )
                PasswordTextField(
                    value = newUninstallPassword,
                    onValueChange = {
                        newUninstallPassword = it
                        errorMessage = null
                    },
                    label = "Password Hapus Baru",
                    imeAction = ImeAction.Next
                )
                PasswordTextField(
                    value = confirmUninstallPassword,
                    onValueChange = {
                        confirmUninstallPassword = it
                        errorMessage = null
                    },
                    label = "Konfirmasi Password Hapus",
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

@Composable
fun VerifyUninstallPasswordDialog(
    passwordManager: PasswordManager,
    title: String,
    description: String,
    confirmButtonText: String = "Konfirmasi",
    onDismiss: () -> Unit,
    onVerified: () -> Unit
) {
    val hasUninstall = remember(passwordManager) { passwordManager.hasUninstallPassword() }
    var password by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun submit() {
        when (val result = passwordManager.verifyPassword(password, PasswordTier.UNINSTALL)) {
            VerificationResult.Success -> onVerified()
            is VerificationResult.WrongPassword -> {
                val label = if (hasUninstall) "Password Hapus" else "Password Sulit"
                errorMessage = "$label salah. Sisa percobaan: ${result.attemptsRemaining}."
            }
            is VerificationResult.LockedOut -> {
                errorMessage = "Terlalu banyak percobaan salah. Tunggu ${result.remainingSeconds} detik."
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                PasswordTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        errorMessage = null
                    },
                    label = if (hasUninstall) "Password Hapus" else "Password Sulit",
                    isError = errorMessage != null,
                    supportingText = errorMessage,
                    imeAction = ImeAction.Done,
                    onImeAction = { submit() }
                )
            }
        },
        confirmButton = {
            Button(onClick = { submit() }) {
                Text(confirmButtonText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
