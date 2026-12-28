package com.appblocker.shield.ui.setup

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.appblocker.shield.R
import com.appblocker.shield.data.PasswordManager
import com.appblocker.shield.data.PasswordValidationResult
import com.appblocker.shield.ui.components.PasswordTextField
import com.appblocker.shield.ui.theme.EmeraldSuccess

@Composable
fun SetupPasswordScreen(
    passwordManager: PasswordManager,
    onPasswordCreated: () -> Unit
) {
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val hasMinLength = password.length >= PasswordManager.MIN_PASSWORD_LENGTH
    val hasLetter = password.any { it.isLetter() }
    val hasDigit = password.any { it.isDigit() }
    val matchesConfirm = password.isNotEmpty() && password == confirmPassword
    val isReady = hasMinLength && hasLetter && hasDigit && matchesConfirm

    fun submit() {
        val validation = passwordManager.validatePasswordFormat(password)
        if (validation is PasswordValidationResult.Invalid) {
            errorMessage = validation.message
            return
        }
        if (password != confirmPassword) {
            errorMessage = "Konfirmasi password tidak cocok."
            return
        }
        val result = passwordManager.setInitialPassword(password)
        if (result is PasswordValidationResult.Valid) {
            errorMessage = null
            onPasswordCreated()
        } else if (result is PasswordValidationResult.Invalid) {
            errorMessage = result.message
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_shield),
                contentDescription = "AppShield",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Selamat Datang di AppShield",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Buat Password Sulit (Utama) untuk membuka AppShield, Anti-Uninstall, dan aplikasi ketat. Password Mudah bisa diatur nanti di Pengaturan.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(24.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                PasswordTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        errorMessage = null
                    },
                    label = "Password Sulit (Utama)",
                    imeAction = ImeAction.Next
                )

                Spacer(modifier = Modifier.height(12.dp))

                PasswordTextField(
                    value = confirmPassword,
                    onValueChange = {
                        confirmPassword = it
                        errorMessage = null
                    },
                    label = "Konfirmasi Password",
                    isError = errorMessage != null,
                    supportingText = errorMessage,
                    imeAction = ImeAction.Done,
                    onImeAction = { submit() }
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Syarat Password",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(8.dp))

                RequirementRow("Minimal ${PasswordManager.MIN_PASSWORD_LENGTH} karakter", hasMinLength)
                RequirementRow("Mengandung huruf (A–Z / a–z)", hasLetter)
                RequirementRow("Mengandung angka (0–9)", hasDigit)
                RequirementRow("Konfirmasi password cocok", matchesConfirm)

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = { submit() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    enabled = isReady,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = "Simpan & Mulai",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun RequirementRow(text: String, met: Boolean) {
    Row(
        modifier = Modifier.padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(
                    if (met) EmeraldSuccess else MaterialTheme.colorScheme.surfaceVariant
                ),
            contentAlignment = Alignment.Center
        ) {
            if (met) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondary,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = if (met) {
                EmeraldSuccess
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
    }
}
