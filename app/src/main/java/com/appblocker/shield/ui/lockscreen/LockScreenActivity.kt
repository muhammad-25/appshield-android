package com.appblocker.shield.ui.lockscreen

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.appblocker.shield.R
import com.appblocker.shield.data.AppContainer
import com.appblocker.shield.data.PasswordManager
import com.appblocker.shield.data.RelockPolicy
import com.appblocker.shield.data.UnlockSessionManager
import com.appblocker.shield.data.VerificationResult
import com.appblocker.shield.ui.components.AppIconImage
import com.appblocker.shield.ui.components.PasswordTextField
import com.appblocker.shield.ui.theme.AppShieldTheme
import kotlinx.coroutines.delay

class LockScreenActivity : ComponentActivity() {

    private var targetPackageState by mutableStateOf("")
    private var isSettingsGuardState by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        updateTargetFromIntent(intent)

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    goHomeAndFinish()
                }
            }
        )

        val container = AppContainer.get(this)

        setContent {
            AppShieldTheme {
                val targetPackage = targetPackageState
                val isSettingsGuard = isSettingsGuardState
                val appName = remember(targetPackage, isSettingsGuard) {
                    if (isSettingsGuard) {
                        "Proteksi Anti-Uninstall"
                    } else {
                        container.installedAppsRepository.getAppName(targetPackage)
                    }
                }
                val appIcon = remember(targetPackage, isSettingsGuard) {
                    if (isSettingsGuard) {
                        null
                    } else {
                        container.installedAppsRepository.getAppIcon(targetPackage)
                    }
                }

                LockScreenContent(
                    passwordManager = container.passwordManager,
                    targetPackage = targetPackage,
                    title = appName,
                    subtitle = if (isSettingsGuard) {
                        "Halaman Pengaturan atau Uninstall dilindungi oleh AppShield."
                    } else {
                        when (container.preferencesRepository.relockPolicy.value) {
                            RelockPolicy.AFTER_10_MINUTES ->
                                "Aplikasi ini diblokir. Masukkan password teks untuk akses selama 10 menit."
                            RelockPolicy.AFTER_5_MINUTES ->
                                "Aplikasi ini diblokir. Masukkan password teks untuk akses selama 5 menit."
                            else ->
                                "Aplikasi ini diblokir. Masukkan password teks untuk membukanya."
                        }
                    },
                    isSettingsGuard = isSettingsGuard,
                    appIconDrawable = appIcon,
                    onUnlocked = {
                        val unlockKey = if (isSettingsGuard) {
                            UnlockSessionManager.SETTINGS_GUARD_KEY
                        } else {
                            targetPackage
                        }
                        container.unlockSessionManager.markUnlocked(unlockKey)
                        finish()
                    },
                    onGoHome = { goHomeAndFinish() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        updateTargetFromIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        isLockScreenVisible = true
    }

    override fun onPause() {
        isLockScreenVisible = false
        super.onPause()
    }

    private fun updateTargetFromIntent(intent: Intent?) {
        targetPackageState = intent
            ?.getStringExtra(EXTRA_TARGET_PACKAGE)
            .orEmpty()
        isSettingsGuardState = intent
            ?.getBooleanExtra(EXTRA_IS_SETTINGS_GUARD, false)
            ?: false
    }

    private fun goHomeAndFinish() {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(homeIntent)
        finish()
    }

    companion object {
        const val EXTRA_TARGET_PACKAGE = "extra_target_package"
        const val EXTRA_IS_SETTINGS_GUARD = "extra_is_settings_guard"

        @Volatile
        var isLockScreenVisible: Boolean = false
    }
}

@Composable
private fun LockScreenContent(
    passwordManager: PasswordManager,
    targetPackage: String,
    title: String,
    subtitle: String,
    isSettingsGuard: Boolean,
    appIconDrawable: android.graphics.drawable.Drawable?,
    onUnlocked: () -> Unit,
    onGoHome: () -> Unit
) {
    var password by remember(targetPackage, isSettingsGuard) { mutableStateOf("") }
    var errorMessage by remember(targetPackage, isSettingsGuard) { mutableStateOf<String?>(null) }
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
        when (val result = passwordManager.verifyPassword(password)) {
            VerificationResult.Success -> {
                password = ""
                errorMessage = null
                onUnlocked()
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
        if (isSettingsGuard) {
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
        } else {
            AppIconImage(
                cacheKey = targetPackage,
                drawable = appIconDrawable,
                contentDescription = title,
                size = 76.dp
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = subtitle,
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
                    label = "Password Teks",
                    enabled = lockoutSeconds == 0,
                    isError = errorMessage != null || lockoutSeconds > 0,
                    supportingText = if (lockoutSeconds > 0) {
                        "Terkunci sementara. Coba lagi dalam $lockoutSeconds detik."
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
                            "Buka Kunci"
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                TextButton(
                    onClick = onGoHome,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Kembali ke Beranda")
                }
            }
        }
    }
}
