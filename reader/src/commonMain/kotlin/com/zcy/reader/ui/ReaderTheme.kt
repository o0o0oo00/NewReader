package com.zcy.reader.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.zcy.reader.config.ReaderThemeType

private val ReaderTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 30.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF9A3B26),
    onPrimary = Color(0xFFFFF9F1),
    primaryContainer = Color(0xFFF6E2D7),
    onPrimaryContainer = Color(0xFF4F1F12),
    secondary = Color(0xFF6B604F),
    onSecondary = Color(0xFFFFFAF2),
    secondaryContainer = Color(0xFFEFE6D5),
    onSecondaryContainer = Color(0xFF2F281E),
    tertiary = Color(0xFF8A5A2B),
    onTertiary = Color(0xFFFFF8F0),
    tertiaryContainer = Color(0xFFF2DFC7),
    onTertiaryContainer = Color(0xFF3E2610),
    background = Color(0xFFF8F3E9),
    onBackground = Color(0xFF2A241D),
    surface = Color(0xFFF3ECDF),
    onSurface = Color(0xFF2F2820),
    surfaceVariant = Color(0xFFEBE2D2),
    onSurfaceVariant = Color(0xFF766A5B),
    outlineVariant = Color(0xFFDED3C0),
    error = Color(0xFFB3261E),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFE6A08C),
    onPrimary = Color(0xFF3A130A),
    primaryContainer = Color(0xFF5A2A1E),
    onPrimaryContainer = Color(0xFFFFD9CE),
    secondary = Color(0xFFD6C6B2),
    onSecondary = Color(0xFF3A2F24),
    secondaryContainer = Color(0xFF4A3E33),
    onSecondaryContainer = Color(0xFFF0E2D1),
    tertiary = Color(0xFFE3B27C),
    onTertiary = Color(0xFF422B10),
    tertiaryContainer = Color(0xFF5C3F1F),
    onTertiaryContainer = Color(0xFFFFDDB9),
    background = Color(0xFF14110E),
    onBackground = Color(0xFFE9E1D6),
    surface = Color(0xFF1E1915),
    onSurface = Color(0xFFDCD3C7),
    surfaceVariant = Color(0xFF2C251F),
    onSurfaceVariant = Color(0xFFB4A896),
    outlineVariant = Color(0xFF3D352D),
    error = Color(0xFFF2B8B5),
)

private val GreenColors = lightColorScheme(
    primary = Color(0xFF2E7D32),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB7DDB9),
    onPrimaryContainer = Color(0xFF0E2D12),
    secondary = Color(0xFF4F6354),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD5E8D6),
    onSecondaryContainer = Color(0xFF1B2E1E),
    tertiary = Color(0xFF6B5B3A),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEFE2C8),
    onTertiaryContainer = Color(0xFF3A2E16),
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
    secondary = Color(0xFF6D5B4A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF0E0CB),
    onSecondaryContainer = Color(0xFF38291B),
    tertiary = Color(0xFF7D5B2C),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF5DEBC),
    onTertiaryContainer = Color(0xFF3F2A0F),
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
    MaterialTheme(colorScheme = theme.colorScheme(), typography = ReaderTypography, content = content)
}
