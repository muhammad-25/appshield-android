package com.appblocker.shield.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val IndigoPrimary = Color(0xFF3949AB)
val IndigoPrimaryDark = Color(0xFF283593)
val IndigoContainerLight = Color(0xFFE8EAF6)
val IndigoContainerDark = Color(0xFF1E2552)
val EmeraldSuccess = Color(0xFF16A34A)
val EmeraldContainerLight = Color(0xFFDCFCE7)
val AmberWarning = Color(0xFFD97706)
val AmberContainerLight = Color(0xFFFEF3C7)
val CrimsonError = Color(0xFFDC2626)
val CrimsonContainerLight = Color(0xFFFEE2E2)

private val LightColorScheme = lightColorScheme(
    primary = IndigoPrimary,
    onPrimary = Color.White,
    primaryContainer = IndigoContainerLight,
    onPrimaryContainer = IndigoPrimaryDark,
    secondary = EmeraldSuccess,
    onSecondary = Color.White,
    secondaryContainer = EmeraldContainerLight,
    onSecondaryContainer = Color(0xFF14532D),
    error = CrimsonError,
    onError = Color.White,
    background = Color(0xFFF6F7FB),
    onBackground = Color(0xFF111827),
    surface = Color.White,
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFECEEF5),
    onSurfaceVariant = Color(0xFF4B5563)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF8C9EFF),
    onPrimary = Color(0xFF10194A),
    primaryContainer = IndigoContainerDark,
    onPrimaryContainer = Color(0xFFE0E5FF),
    secondary = Color(0xFF4ADE80),
    onSecondary = Color(0xFF052E16),
    secondaryContainer = Color(0xFF14532D),
    onSecondaryContainer = Color(0xFFDCFCE7),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    background = Color(0xFF0F121D),
    onBackground = Color(0xFFF3F4F6),
    surface = Color(0xFF171B2A),
    onSurface = Color(0xFFF3F4F6),
    surfaceVariant = Color(0xFF23293E),
    onSurfaceVariant = Color(0xFFB6BECE)
)

@Composable
fun AppShieldTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
