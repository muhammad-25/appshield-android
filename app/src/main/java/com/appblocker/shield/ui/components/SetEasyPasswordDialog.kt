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

@Composable
fun SetEasyPasswordDialog(
    passwordManager: PasswordManager,
    isUpdating: Boolean,
    helperText: String? = null,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    var hardPassword by remember { mutableStateOf("") }
    var newEasyPassword by remember { mutableStateOf("") }
    var confirmEasyPassword by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun submit() {
        if (newEasyPassword != confirmEasyPassword) {
            errorMessage = "Konfirmasi Password Mudah tidak cocok."
            return
        }
        when (val result = passwordManager.setOrChangeEasyPassword(hardPassword, newEasyPassword)) {
            ChangePasswordResult.Success -> onSaved()
            is ChangePasswordResult.Error -> errorMessage = result.message
            is ChangePasswordResult.LockedOut -> {
                errorMessage = "Terlalu banyak percobaan salah. Tunggu ${result.remainingSeconds} detik."
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isUpdating) "Ubah Password Mudah" else "Atur Password Mudah") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = helperText ?: "Verifikasi Password Sulit terlebih dahulu. Password Mudah minimal 6 karakter (huruf & angka).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                PasswordTextField(
                    value = hardPassword,
                    onValueChange = {
                        hardPassword = it
                        errorMessage = null
                    },
                    label = "Password Sulit (Verifikasi)",
                    imeAction = ImeAction.Next
                )
                PasswordTextField(
                    value = newEasyPassword,
                    onValueChange = {
                        newEasyPassword = it
                        errorMessage = null
                    },
                    label = "Password Mudah Baru",
                    imeAction = ImeAction.Next
                )
                PasswordTextField(
                    value = confirmEasyPassword,
                    onValueChange = {
                        confirmEasyPassword = it
                        errorMessage = null
                    },
                    label = "Konfirmasi Password Mudah",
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
