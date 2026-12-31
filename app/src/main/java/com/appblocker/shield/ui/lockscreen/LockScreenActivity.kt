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
import com.appblocker.shield.data.PasswordTier
import com.appblocker.shield.data.RelockPolicy
import com.appblocker.shield.data.UnlockSessionManager
import com.appblocker.shield.data.VerificationResult
import com.appblocker.shield.ui.components.AppIconImage
import com.appblocker.shield.ui.components.PasswordTextField
import com.appblocker.shield.ui.theme.AppShieldTheme
import com.appblocker.shield.ui.theme.CrimsonContainerLight
import com.appblocker.shield.ui.theme.EmeraldContainerLight
import kotlinx.coroutines.delay
import androidx.compose.ui.graphics.Color

class LockScreenActivity : ComponentActivity() {

    private var targetPackageState by mutableStateOf("")
    private var isSettingsGuardState by mutableStateOf(false)
    private var passwordTierState by mutableStateOf(PasswordTier.HARD)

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
                val requestedTier = passwordTierState
                val effectiveTier = if (isSettingsGuard) {
                    if (container.passwordManager.hasUninstallPassword()) PasswordTier.UNINSTALL else PasswordTier.HARD
                } else if (requestedTier == PasswordTier.EASY && !container.passwordManager.hasEasyPassword()) {
                    PasswordTier.HARD
                } else {
                    requestedTier
                }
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
                    passwordTier = effectiveTier,
                    title = appName,
                    subtitle = if (isSettingsGuard) {
                        "Halaman Pengaturan atau Uninstall dilindungi oleh ${effectiveTier.label}."
                    } else {
                        when (container.preferencesRepository.relockPolicy.value) {
                            RelockPolicy.AFTER_10_MINUTES ->
                                "Masukkan ${effectiveTier.label} untuk akses selama 10 menit."
                            RelockPolicy.AFTER_5_MINUTES ->
                                "Masukkan ${effectiveTier.label} untuk akses selama 5 menit."
                            else ->
                                "Masukkan ${effectiveTier.label} untuk membuka aplikasi ini."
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
        val tierRaw = intent?.getStringExtra(EXTRA_PASSWORD_TIER)
        passwordTierState = PasswordTier.entries.firstOrNull { it.name == tierRaw }
            ?: PasswordTier.HARD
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
        const val EXTRA_PASSWORD_TIER = "extra_password_tier"

        @Volatile
        var isLockScreenVisible: Boolean = false
    }
}

@Composable
private fun LockScreenContent(
    passwordManager: PasswordManager,
    targetPackage: String,
    passwordTier: PasswordTier,
    title: String,
    subtitle: String,
    isSettingsGuard: Boolean,
    appIconDrawable: android.graphics.drawable.Drawable?,
    onUnlocked: () -> Unit,
    onGoHome: () -> Unit
) {
    var password by remember(targetPackage, isSettingsGuard, passwordTier) { mutableStateOf("") }
    var errorMessage by remember(targetPackage, isSettingsGuard, passwordTier) { mutableStateOf<String?>(null) }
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
        when (val result = passwordManager.verifyPassword(password, passwordTier)) {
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

        val (badgeBg, badgeText) = when (passwordTier) {
            PasswordTier.EASY -> EmeraldContainerLight to Color(0xFF14532D)
            PasswordTier.UNINSTALL -> CrimsonContainerLight to Color(0xFF991B1B)
            PasswordTier.HARD -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(badgeBg)
                .padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            Text(
                text = passwordTier.label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = badgeText
            )
        }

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
                    label = passwordTier.label,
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
