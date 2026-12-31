package com.appblocker.shield.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.appblocker.shield.data.PasswordManager
import com.appblocker.shield.data.VerificationResult
import com.appblocker.shield.ui.components.PasswordTextField
import kotlinx.coroutines.delay

@Composable
fun AppAuthScreen(
    passwordManager: PasswordManager,
    onAuthenticated: () -> Unit
) {
    val hasEasyPassword = remember(passwordManager) { passwordManager.hasEasyPassword() }
    var password by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var lockoutSeconds by remember {
        mutableIntStateOf(passwordManager.getRemainingLockoutSeconds())
    }

    LaunchedEffect(lockoutSeconds) {
        if (lockoutSeconds > 0) {
            delay(1000L)
            val remaining = passwordManager.getRemainingLockoutSeconds()
            lockoutSeconds = remaining
            if (remaining == 0) {
                errorMessage = null
            }
        }
    }

    fun attemptUnlock() {
        if (lockoutSeconds > 0) return
        if (password.isEmpty()) {
            errorMessage = "Masukkan password terlebih dahulu."
            return
        }
        when (val result = passwordManager.verifyAppLoginPassword(password)) {
            VerificationResult.Success -> {
                errorMessage = null
                password = ""
                onAuthenticated()
            }
            is VerificationResult.WrongPassword -> {
                password = ""
                errorMessage = "Password salah. Sisa percobaan: ${result.attemptsRemaining}."
            }
            is VerificationResult.LockedOut -> {
                password = ""
                lockoutSeconds = result.remainingSeconds
                errorMessage = null
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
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
                imageVector = Icons.Default.Lock,
                contentDescription = "Terkunci",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Buka AppShield",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = if (hasEasyPassword) {
                "Masukkan Password Mudah atau Password Sulit untuk membuka AppShield."
            } else {
                "Masukkan Password Sulit untuk mengelola aplikasi yang diblokir dan pengaturan keamanan."
            },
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
                        if (errorMessage != null) errorMessage = null
                    },
                    label = if (hasEasyPassword) "Password Mudah / Sulit" else "Password Sulit",
                    enabled = lockoutSeconds == 0,
                    isError = errorMessage != null || lockoutSeconds > 0,
                    supportingText = if (lockoutSeconds > 0) {
                        "Terlalu banyak percobaan salah. Coba lagi dalam $lockoutSeconds detik."
                    } else {
                        errorMessage
                    },
                    imeAction = ImeAction.Done,
                    onImeAction = { attemptUnlock() }
                )

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = { attemptUnlock() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    enabled = lockoutSeconds == 0,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = if (lockoutSeconds > 0) {
                            "Tunggu $lockoutSeconds dtk"
                        } else {
                            "Masuk"
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
