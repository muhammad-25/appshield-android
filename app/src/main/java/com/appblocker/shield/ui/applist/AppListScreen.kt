package com.appblocker.shield.ui.applist

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.appblocker.shield.data.HardLockPolicy
import com.appblocker.shield.data.InstalledAppInfo
import com.appblocker.shield.data.PasswordTier
import com.appblocker.shield.ui.components.AppIconImage
import com.appblocker.shield.ui.theme.EmeraldContainerLight

private enum class AppFilter { ALL, BLOCKED, HARD, EASY }

@Composable
fun AppListScreen(
    apps: List<InstalledAppInfo>,
    blockedAppTiers: Map<String, PasswordTier>,
    hasEasyPassword: Boolean,
    permanentHardLock: Boolean = false,
    isLoading: Boolean,
    onSetAppLockTier: (String, PasswordTier?) -> Unit,
    onRequestSetupEasyPassword: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(AppFilter.ALL) }
    var pendingPermanentHardApp by remember { mutableStateOf<InstalledAppInfo?>(null) }

    val hardCount = remember(blockedAppTiers) {
        blockedAppTiers.values.count { it == PasswordTier.HARD }
    }
    val easyCount = remember(blockedAppTiers) {
        blockedAppTiers.values.count { it == PasswordTier.EASY }
    }

    val filteredApps = remember(apps, blockedAppTiers, searchQuery, filter) {
        val query = searchQuery.trim().lowercase()
        apps.filter { app ->
            val tier = blockedAppTiers[app.packageName]
            val matchesFilter = when (filter) {
                AppFilter.ALL -> true
                AppFilter.BLOCKED -> tier != null
                AppFilter.HARD -> tier == PasswordTier.HARD
                AppFilter.EASY -> tier == PasswordTier.EASY
            }
            val matchesQuery = query.isEmpty() ||
                app.appName.lowercase().contains(query) ||
                app.packageName.lowercase().contains(query)
            matchesFilter && matchesQuery
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("Cari nama atau package aplikasi...") },
            leadingIcon = {
                Icon(imageVector = Icons.Default.Search, contentDescription = "Cari")
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(imageVector = Icons.Default.Clear, contentDescription = "Hapus")
                    }
                }
            },
            shape = RoundedCornerShape(14.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = filter == AppFilter.ALL,
                onClick = { filter = AppFilter.ALL },
                label = { Text("Semua (${apps.size})") }
            )
            FilterChip(
                selected = filter == AppFilter.BLOCKED,
                onClick = { filter = AppFilter.BLOCKED },
                label = { Text("Diblokir (${blockedAppTiers.size})") }
            )
            FilterChip(
                selected = filter == AppFilter.HARD,
                onClick = { filter = AppFilter.HARD },
                label = { Text("Sulit ($hardCount)") }
            )
            FilterChip(
                selected = filter == AppFilter.EASY,
                onClick = { filter = AppFilter.EASY },
                label = { Text("Mudah ($easyCount)") }
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        when {
            isLoading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Memuat daftar aplikasi...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            filteredApps.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when {
                            searchQuery.isNotBlank() ->
                                "Tidak ada aplikasi yang cocok dengan pencarian."
                            filter == AppFilter.HARD ->
                                "Belum ada aplikasi dengan Password Sulit."
                            filter == AppFilter.EASY ->
                                "Belum ada aplikasi dengan Password Mudah."
                            filter == AppFilter.BLOCKED ->
                                "Belum ada aplikasi yang diblokir."
                            else ->
                                "Tidak ada aplikasi ditemukan."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(items = filteredApps, key = { it.packageName }) { app ->
                        val currentTier = blockedAppTiers[app.packageName]
                        val isPermanentlyHardLocked = HardLockPolicy.isPermanentlyLocked(
                            currentTier = currentTier,
                            permanentHardLockEnabled = permanentHardLock
                        )
                        AppListItem(
                            app = app,
                            currentTier = currentTier,
                            isPermanentlyHardLocked = isPermanentlyHardLocked,
                            onSelectTier = { targetTier ->
                                if (isPermanentlyHardLocked && targetTier != PasswordTier.HARD) {
                                    return@AppListItem
                                }
                                if (targetTier == PasswordTier.HARD &&
                                    currentTier != PasswordTier.HARD &&
                                    permanentHardLock
                                ) {
                                    pendingPermanentHardApp = app
                                } else if (targetTier == PasswordTier.EASY && !hasEasyPassword) {
                                    onRequestSetupEasyPassword(app.packageName)
                                } else {
                                    onSetAppLockTier(app.packageName, targetTier)
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    val confirmApp = pendingPermanentHardApp
    if (confirmApp != null) {
        AlertDialog(
            onDismissRequest = { pendingPermanentHardApp = null },
            title = { Text("Kunci Permanen ke Password Sulit?") },
            text = {
                Text(
                    text = "Mode Kunci Permanen sedang aktif. Jika ${confirmApp.appName} dimasukkan ke Password Sulit, blokirnya tidak akan bisa dihapus atau dipindahkan ke Password Mudah lagi. Lanjutkan?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSetAppLockTier(confirmApp.packageName, PasswordTier.HARD)
                        pendingPermanentHardApp = null
                    }
                ) {
                    Text("Kunci Permanen")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingPermanentHardApp = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun AppListItem(
    app: InstalledAppInfo,
    currentTier: PasswordTier?,
    isPermanentlyHardLocked: Boolean,
    onSelectTier: (PasswordTier?) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIconImage(
                    cacheKey = app.packageName,
                    drawable = app.icon,
                    contentDescription = app.appName,
                    size = 42.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.appName,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = app.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = currentTier == null,
                    enabled = !isPermanentlyHardLocked,
                    onClick = { onSelectTier(null) },
                    label = { Text("Off") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = currentTier == PasswordTier.EASY,
                    enabled = !isPermanentlyHardLocked,
                    onClick = { onSelectTier(PasswordTier.EASY) },
                    label = { Text("Mudah") },
                    modifier = Modifier.weight(1f),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmeraldContainerLight,
                        selectedLabelColor = Color(0xFF14532D)
                    )
                )
                FilterChip(
                    selected = currentTier == PasswordTier.HARD,
                    onClick = { onSelectTier(PasswordTier.HARD) },
                    label = { Text("Sulit") },
                    modifier = Modifier.weight(1f),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
            }

            if (isPermanentlyHardLocked) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Terkunci permanen di Password Sulit",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
