package com.appblocker.shield

import android.Manifest
import android.app.ActivityManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.appblocker.shield.data.AppContainer
import com.appblocker.shield.data.InstalledAppInfo
import com.appblocker.shield.data.PasswordTier
import com.appblocker.shield.data.UnlockSessionManager
import com.appblocker.shield.service.OemAutostartHelper
import com.appblocker.shield.service.PermissionStatusHelper
import com.appblocker.shield.service.ProtectionForegroundService
import com.appblocker.shield.ui.applist.AppListScreen
import com.appblocker.shield.ui.auth.AppAuthScreen
import com.appblocker.shield.ui.components.SetEasyPasswordDialog
import com.appblocker.shield.ui.components.UpdateDialog
import com.appblocker.shield.ui.components.VerifyUninstallPasswordDialog
import com.appblocker.shield.ui.dashboard.DashboardScreen
import com.appblocker.shield.ui.settings.SettingsScreen
import com.appblocker.shield.ui.setup.SetupPasswordScreen
import com.appblocker.shield.ui.theme.AppShieldTheme
import com.appblocker.shield.update.UpdateCheckResult
import com.appblocker.shield.update.UpdateInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class AppTab(val label: String) {
    HOME("Beranda"),
    APPS("Aplikasi"),
    SETTINGS("Pengaturan")
}

class MainActivity : ComponentActivity() {

    private var suppressNextRelock = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = AppContainer.get(this)
        applyExcludeFromRecents(container.preferencesRepository.hideFromRecents.value)

        setContent {
            AppShieldTheme {
                AppShieldRoot(
                    container = container,
                    onLaunchSystemScreen = { intent ->
                        suppressNextRelock = true
                        container.unlockSessionManager.markUnlocked(
                            UnlockSessionManager.SETTINGS_GUARD_KEY
                        )
                        runCatching { startActivity(intent) }
                    },
                    onLaunchExternalUrl = { intent ->
                        suppressNextRelock = true
                        runCatching { startActivity(intent) }
                    },
                    consumeSuppressRelock = {
                        val value = suppressNextRelock
                        suppressNextRelock = false
                        value
                    },
                    refreshProtectionStatus = {
                        PermissionStatusHelper.getStatus(this@MainActivity)
                    },
                    buildUsageAccessIntent = {
                        PermissionStatusHelper.buildUsageAccessSettingsIntent()
                    },
                    buildOverlayIntent = {
                        PermissionStatusHelper.buildOverlayPermissionIntent(this@MainActivity)
                    },
                    buildBatteryOptimizationIntent = {
                        PermissionStatusHelper.buildBatteryOptimizationIntent(this@MainActivity)
                    },
                    buildDeviceAdminIntent = {
                        PermissionStatusHelper.buildDeviceAdminIntent(this@MainActivity)
                    },
                    onApplyHideFromRecents = { exclude ->
                        applyExcludeFromRecents(exclude)
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val exclude = AppContainer.get(this).preferencesRepository.hideFromRecents.value
        applyExcludeFromRecents(exclude)
    }

    private fun applyExcludeFromRecents(exclude: Boolean) {
        val am = getSystemService(ACTIVITY_SERVICE) as? ActivityManager ?: return
        runCatching {
            am.appTasks.forEach { task ->
                task.setExcludeFromRecents(exclude)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppShieldRoot(
    container: AppContainer,
    onLaunchSystemScreen: (Intent) -> Unit,
    onLaunchExternalUrl: (Intent) -> Unit,
    consumeSuppressRelock: () -> Boolean,
    refreshProtectionStatus: () -> com.appblocker.shield.service.ProtectionStatus,
    buildUsageAccessIntent: () -> Intent,
    buildOverlayIntent: () -> Intent,
    buildBatteryOptimizationIntent: () -> Intent,
    buildDeviceAdminIntent: () -> Intent,
    onApplyHideFromRecents: (Boolean) -> Unit
) {
    var hasPassword by remember { mutableStateOf(container.passwordManager.hasPassword()) }
    var hasEasyPassword by remember { mutableStateOf(container.passwordManager.hasEasyPassword()) }
    var hasUninstallPassword by remember { mutableStateOf(container.passwordManager.hasUninstallPassword()) }
    var showDisableAntiUninstallDialog by remember { mutableStateOf(false) }
    var pendingEasyAppPackage by remember { mutableStateOf<String?>(null) }
    var isAuthenticated by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf(AppTab.HOME) }
    var protectionStatus by remember { mutableStateOf(refreshProtectionStatus()) }

    val updateManager = container.appUpdateManager
    val coroutineScope = rememberCoroutineScope()
    val currentVersion = BuildConfig.VERSION_NAME
    val context = LocalContext.current

    var hasAutoCheckedUpdate by remember { mutableStateOf(false) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var availableUpdate by remember { mutableStateOf<UpdateInfo?>(null) }
    var updateStatusMessage by remember { mutableStateOf<String?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }

    fun runUpdateCheck(manual: Boolean) {
        if (isCheckingUpdate) return
        isCheckingUpdate = true
        updateStatusMessage = null
        coroutineScope.launch {
            when (val result = updateManager.checkForUpdate(currentVersion)) {
                is UpdateCheckResult.UpdateAvailable -> {
                    availableUpdate = result.info
                    updateStatusMessage = "Versi baru v${result.info.versionName} tersedia."
                    if (manual) showUpdateDialog = true
                }
                is UpdateCheckResult.UpToDate -> {
                    availableUpdate = null
                    updateStatusMessage = "Aplikasi sudah versi terbaru (v$currentVersion)."
                }
                is UpdateCheckResult.Error -> {
                    if (manual) {
                        updateStatusMessage = result.message
                    }
                }
            }
            isCheckingUpdate = false
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    val refreshed = refreshProtectionStatus()
                    protectionStatus = refreshed
                    if (hasPassword && refreshed.usageAccessEnabled && !ProtectionForegroundService.isRunning) {
                        ProtectionForegroundService.start(context)
                    }
                    consumeSuppressRelock()
                }
                Lifecycle.Event.ON_STOP -> {
                    if (hasPassword && !consumeSuppressRelock()) {
                        isAuthenticated = false
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    if (!hasPassword) {
        SetupPasswordScreen(
            passwordManager = container.passwordManager,
            onPasswordCreated = {
                hasPassword = true
                isAuthenticated = true
            }
        )
        return
    }

    if (!isAuthenticated) {
        AppAuthScreen(
            passwordManager = container.passwordManager,
            onAuthenticated = { isAuthenticated = true }
        )
        return
    }

    val blockedAppTiers by container.preferencesRepository.blockedAppTiers.collectAsState()
    val hardBlockedCount = remember(blockedAppTiers) {
        blockedAppTiers.values.count { it == PasswordTier.HARD }
    }
    val easyBlockedCount = remember(blockedAppTiers) {
        blockedAppTiers.values.count { it == PasswordTier.EASY }
    }
    val antiUninstallEnabled by container.preferencesRepository.antiUninstallEnabled.collectAsState()
    val strictSettingsLock by container.preferencesRepository.strictSettingsLock.collectAsState()
    val hideFromRecents by container.preferencesRepository.hideFromRecents.collectAsState()
    val permanentHardLock by container.preferencesRepository.permanentHardLock.collectAsState()
    val relockPolicy by container.preferencesRepository.relockPolicy.collectAsState()

    var installedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var isLoadingApps by remember { mutableStateOf(true) }
    var hasRequestedNotification by remember { mutableStateOf(false) }

    val oemAutostartInfo = remember(context) { OemAutostartHelper.resolve(context) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(Unit) {
        isLoadingApps = true
        installedApps = withContext(Dispatchers.IO) {
            container.installedAppsRepository.loadLaunchableApps()
        }
        isLoadingApps = false
    }

    LaunchedEffect(isAuthenticated) {
        if (isAuthenticated) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasRequestedNotification) {
                hasRequestedNotification = true
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            if (protectionStatus.usageAccessEnabled) {
                ProtectionForegroundService.start(context)
            }
            if (!hasAutoCheckedUpdate) {
                hasAutoCheckedUpdate = true
                runUpdateCheck(manual = false)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = when (selectedTab) {
                            AppTab.HOME -> "AppShield"
                            AppTab.APPS -> "Daftar Aplikasi"
                            AppTab.SETTINGS -> "Pengaturan"
                        },
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == AppTab.HOME,
                    onClick = { selectedTab = AppTab.HOME },
                    icon = { Icon(Icons.Default.Home, contentDescription = null) },
                    label = { Text(AppTab.HOME.label) }
                )
                NavigationBarItem(
                    selected = selectedTab == AppTab.APPS,
                    onClick = { selectedTab = AppTab.APPS },
                    icon = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_apps),
                            contentDescription = null
                        )
                    },
                    label = { Text(AppTab.APPS.label) }
                )
                NavigationBarItem(
                    selected = selectedTab == AppTab.SETTINGS,
                    onClick = { selectedTab = AppTab.SETTINGS },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    label = { Text(AppTab.SETTINGS.label) }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                AppTab.HOME -> DashboardScreen(
                    protectionStatus = protectionStatus,
                    hardBlockedCount = hardBlockedCount,
                    easyBlockedCount = easyBlockedCount,
                    antiUninstallEnabled = antiUninstallEnabled,
                    relockPolicy = relockPolicy,
                    availableUpdate = availableUpdate,
                    oemBrandLabel = oemAutostartInfo.deviceBrandLabel,
                    oemAutostartGuidance = oemAutostartInfo.guidanceText,
                    onOpenUpdateDialog = { showUpdateDialog = true },
                    onToggleAntiUninstall = { enabled ->
                        if (enabled) {
                            container.preferencesRepository.setAntiUninstallEnabled(true)
                        } else {
                            showDisableAntiUninstallDialog = true
                        }
                    },
                    onEnableUsageAccess = {
                        onLaunchSystemScreen(buildUsageAccessIntent())
                    },
                    onEnableOverlay = {
                        onLaunchSystemScreen(buildOverlayIntent())
                    },
                    onEnableBatteryOptimization = {
                        onLaunchSystemScreen(buildBatteryOptimizationIntent())
                    },
                    onEnableDeviceAdmin = {
                        onLaunchSystemScreen(buildDeviceAdminIntent())
                    },
                    onOpenOemAutostart = {
                        onLaunchSystemScreen(oemAutostartInfo.intent)
                    },
                    onOpenAppList = { selectedTab = AppTab.APPS }
                )
                AppTab.APPS -> AppListScreen(
                    apps = installedApps,
                    blockedAppTiers = blockedAppTiers,
                    hasEasyPassword = hasEasyPassword,
                    permanentHardLock = permanentHardLock,
                    isLoading = isLoadingApps,
                    onSetAppLockTier = { pkg, tier ->
                        container.preferencesRepository.setAppLockTier(pkg, tier)
                    },
                    onRequestSetupEasyPassword = { pkg ->
                        pendingEasyAppPackage = pkg
                    }
                )
                AppTab.SETTINGS -> SettingsScreen(
                    passwordManager = container.passwordManager,
                    relockPolicy = relockPolicy,
                    strictSettingsLock = strictSettingsLock,
                    antiUninstallEnabled = antiUninstallEnabled,
                    hideFromRecents = hideFromRecents,
                    permanentHardLock = permanentHardLock,
                    onEnablePermanentHardLock = {
                        container.preferencesRepository.enablePermanentHardLock()
                    },
                    hasEasyPassword = hasEasyPassword,
                    onEasyPasswordChanged = {
                        hasEasyPassword = container.passwordManager.hasEasyPassword()
                    },
                    hasUninstallPassword = hasUninstallPassword,
                    onUninstallPasswordChanged = {
                        hasUninstallPassword = container.passwordManager.hasUninstallPassword()
                    },
                    currentVersion = currentVersion,
                    isCheckingUpdate = isCheckingUpdate,
                    updateStatusMessage = updateStatusMessage,
                    availableUpdate = availableUpdate,
                    onCheckForUpdate = { runUpdateCheck(manual = true) },
                    onOpenUpdateDialog = { showUpdateDialog = true },
                    onSelectRelockPolicy = {
                        container.preferencesRepository.setRelockPolicy(it)
                    },
                    onToggleStrictSettingsLock = {
                        container.preferencesRepository.setStrictSettingsLock(it)
                    },
                    onToggleHideFromRecents = { exclude ->
                        container.preferencesRepository.setHideFromRecents(exclude)
                        onApplyHideFromRecents(exclude)
                    }
                )
            }
        }
    }

    val pendingEasyPkg = pendingEasyAppPackage
    if (pendingEasyPkg != null) {
        val appLabel = remember(pendingEasyPkg) {
            container.installedAppsRepository.getAppName(pendingEasyPkg)
        }
        SetEasyPasswordDialog(
            passwordManager = container.passwordManager,
            isUpdating = false,
            helperText = "Buat Password Mudah terlebih dahulu untuk mengunci $appLabel. Verifikasi dengan Password Sulit.",
            onDismiss = { pendingEasyAppPackage = null },
            onSaved = {
                hasEasyPassword = container.passwordManager.hasEasyPassword()
                container.preferencesRepository.setAppLockTier(pendingEasyPkg, PasswordTier.EASY)
                pendingEasyAppPackage = null
            }
        )
    }

    if (showDisableAntiUninstallDialog) {
        VerifyUninstallPasswordDialog(
            passwordManager = container.passwordManager,
            title = "Matikan Proteksi Anti-Uninstall?",
            description = "Masukkan ${if (hasUninstallPassword) "Password Hapus" else "Password Sulit"} untuk mematikan proteksi Anti-Uninstall.",
            confirmButtonText = "Matikan",
            onDismiss = { showDisableAntiUninstallDialog = false },
            onVerified = {
                showDisableAntiUninstallDialog = false
                container.preferencesRepository.setAntiUninstallEnabled(false)
            }
        )
    }

    val pendingUpdate = availableUpdate
    if (showUpdateDialog && pendingUpdate != null) {
        UpdateDialog(
            currentVersion = currentVersion,
            updateInfo = pendingUpdate,
            onDownloadInBrowser = {
                showUpdateDialog = false
                onLaunchExternalUrl(updateManager.buildOpenReleaseIntent(pendingUpdate))
            },
            onDismiss = { showUpdateDialog = false }
        )
    }
}
