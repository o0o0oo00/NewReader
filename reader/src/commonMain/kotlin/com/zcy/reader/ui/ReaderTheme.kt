package com.zcy.reader.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.zcy.reader.config.ReaderThemeType

private val LightColors = lightColorScheme(
    primary = Color(0xFF2F6B5E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD2EAE4),
    onPrimaryContainer = Color(0xFF0D2B24),
    background = Color(0xFFF8F9FA),
    onBackground = Color(0xFF1F2328),
    surface = Color(0xFFF1F3F4),
    onSurface = Color(0xFF2B2F33),
    surfaceVariant = Color(0xFFE5E9EB),
    onSurfaceVariant = Color(0xFF58616A),
    outlineVariant = Color(0xFFD3DADF),
    error = Color(0xFFB3261E),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7FD3BE),
    onPrimary = Color(0xFF0A2A22),
    primaryContainer = Color(0xFF1E4D43),
    onPrimaryContainer = Color(0xFFC9F1E6),
    background = Color(0xFF121212),
    onBackground = Color(0xFFE6E6E6),
    surface = Color(0xFF1C1F20),
    onSurface = Color(0xFFD5D9DB),
    surfaceVariant = Color(0xFF2A2E30),
    onSurfaceVariant = Color(0xFFAAB2B6),
    outlineVariant = Color(0xFF3A3F42),
    error = Color(0xFFF2B8B5),
)

private val GreenColors = lightColorScheme(
    primary = Color(0xFF2E7D32),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB7DDB9),
    onPrimaryContainer = Color(0xFF0E2D12),
    background = Color(0xFFE8F5E9),
    onBackground = Color(0xFF1B3A1E),
    surface = Color(0xFFDCEFDD),
    onSurface = Color(0xFF234026),
    surfaceVariant = Color(0xFFC8E6C9),
    onSurfaceVariant = Color(0xFF3D5C40),
    outlineVariant = Color(0xFFA9CFAB),
    error = Color(0xFFB3261E),
)

private val YellowColors = lightColorScheme(
    primary = Color(0xFF8D6E63),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEBD0AA),
    onPrimaryContainer = Color(0xFF3A2418),
    background = Color(0xFFFFF8E1),
    onBackground = Color(0xFF3E2F22),
    surface = Color(0xFFFFF0C2),
    onSurface = Color(0xFF4E342E),
    surfaceVariant = Color(0xFFF5E3AE),
    onSurfaceVariant = Color(0xFF6D5548),
    outlineVariant = Color(0xFFDCC596),
    error = Color(0xFFB3261E),
)

internal fun ReaderThemeType.colorScheme() = when (this) {
    ReaderThemeType.LIGHT -> LightColors
    ReaderThemeType.DARK -> DarkColors
    ReaderThemeType.GREEN -> GreenColors
    ReaderThemeType.YELLOW -> YellowColors
}

@Composable
internal fun NewReaderTheme(theme: ReaderThemeType, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = theme.colorScheme(), content = content)
}
