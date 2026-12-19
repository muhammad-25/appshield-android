package com.appblocker.shield

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.appblocker.shield.data.AppContainer
import com.appblocker.shield.data.InstalledAppInfo
import com.appblocker.shield.data.UnlockSessionManager
import com.appblocker.shield.service.PermissionStatusHelper
import com.appblocker.shield.ui.applist.AppListScreen
import com.appblocker.shield.ui.auth.AppAuthScreen
import com.appblocker.shield.ui.dashboard.DashboardScreen
import com.appblocker.shield.ui.settings.SettingsScreen
import com.appblocker.shield.ui.setup.SetupPasswordScreen
import com.appblocker.shield.ui.theme.AppShieldTheme
import kotlinx.coroutines.Dispatchers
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
        val container = AppContainer.get(this)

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
                    consumeSuppressRelock = {
                        val value = suppressNextRelock
                        suppressNextRelock = false
                        value
                    },
                    refreshProtectionStatus = {
                        PermissionStatusHelper.getStatus(this@MainActivity)
                    },
                    buildAccessibilityIntent = {
                        PermissionStatusHelper.buildAccessibilitySettingsIntent()
                    },
                    buildOverlayIntent = {
                        PermissionStatusHelper.buildOverlayPermissionIntent(this@MainActivity)
                    },
                    buildDeviceAdminIntent = {
                        PermissionStatusHelper.buildDeviceAdminIntent(this@MainActivity)
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppShieldRoot(
    container: AppContainer,
    onLaunchSystemScreen: (Intent) -> Unit,
    consumeSuppressRelock: () -> Boolean,
    refreshProtectionStatus: () -> com.appblocker.shield.service.ProtectionStatus,
    buildAccessibilityIntent: () -> Intent,
    buildOverlayIntent: () -> Intent,
    buildDeviceAdminIntent: () -> Intent
) {
    var hasPassword by remember { mutableStateOf(container.passwordManager.hasPassword()) }
    var isAuthenticated by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf(AppTab.HOME) }
    var protectionStatus by remember { mutableStateOf(refreshProtectionStatus()) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    protectionStatus = refreshProtectionStatus()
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

    val blockedPackages by container.preferencesRepository.blockedPackages.collectAsState()
    val antiUninstallEnabled by container.preferencesRepository.antiUninstallEnabled.collectAsState()
    val strictSettingsLock by container.preferencesRepository.strictSettingsLock.collectAsState()
    val relockPolicy by container.preferencesRepository.relockPolicy.collectAsState()

    var installedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var isLoadingApps by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        isLoadingApps = true
        installedApps = withContext(Dispatchers.IO) {
            container.installedAppsRepository.loadLaunchableApps()
        }
        isLoadingApps = false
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
                    blockedCount = blockedPackages.size,
                    antiUninstallEnabled = antiUninstallEnabled,
                    onToggleAntiUninstall = {
                        container.preferencesRepository.setAntiUninstallEnabled(it)
                    },
                    onEnableAccessibility = {
                        onLaunchSystemScreen(buildAccessibilityIntent())
                    },
                    onEnableOverlay = {
                        onLaunchSystemScreen(buildOverlayIntent())
                    },
                    onEnableDeviceAdmin = {
                        onLaunchSystemScreen(buildDeviceAdminIntent())
                    },
                    onOpenAppList = { selectedTab = AppTab.APPS }
                )
                AppTab.APPS -> AppListScreen(
                    apps = installedApps,
                    blockedPackages = blockedPackages,
                    isLoading = isLoadingApps,
                    onToggleBlocked = { pkg ->
                        container.preferencesRepository.toggleAppBlocked(pkg)
                    }
                )
                AppTab.SETTINGS -> SettingsScreen(
                    passwordManager = container.passwordManager,
                    relockPolicy = relockPolicy,
                    strictSettingsLock = strictSettingsLock,
                    antiUninstallEnabled = antiUninstallEnabled,
                    onSelectRelockPolicy = {
                        container.preferencesRepository.setRelockPolicy(it)
                    },
                    onToggleStrictSettingsLock = {
                        container.preferencesRepository.setStrictSettingsLock(it)
                    }
                )
            }
        }
    }
}
