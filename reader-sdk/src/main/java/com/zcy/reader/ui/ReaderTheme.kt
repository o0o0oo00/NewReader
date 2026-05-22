package com.zcy.reader.ui

import android.graphics.Typeface
import android.text.TextPaint
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.zcy.reader.config.ReaderTextConfig
import com.zcy.reader.config.ReaderThemeType
import com.zcy.reader.engine.spToPx

val LightReadingColorScheme by lazy {
    lightColorScheme(
        primary = Color(0xFF6200EE),
        background = Color.White,
        surface = Color(0xFFF5F5F5),
        onBackground = Color.Black,
        onSurface = Color.DarkGray
    )
}

val DarkReadingColorScheme by lazy {
    darkColorScheme(
        primary = Color(0xFFBB86FC),
        background = Color(0xFF121212),
        surface = Color(0xFF1E1E1E),
        onBackground = Color.White,
        onSurface = Color.LightGray
    )
}

val GreenReadingColorScheme by lazy {
    lightColorScheme(
        primary = Color(0xFF2E7D32),
        background = Color(0xFFE8F5E9),
        surface = Color(0xFFC8E6C9),
        onBackground = Color(0xFF1B5E20),
        onSurface = Color(0xFF2E7D32)
    )
}

val YellowReadingColorScheme by lazy {
    lightColorScheme(
        primary = Color(0xFF8D6E63),
        background = Color(0xFFFFF8E1),
        surface = Color(0xFFFFF0C2),
        onBackground = Color(0xFF4E342E),
        onSurface = Color(0xFF5D4037)
    )
}

val LocalColorScheme = compositionLocalOf { LightReadingColorScheme }
val LocalReaderTextConfig = compositionLocalOf { ReaderTextConfig() }
val LocalReaderPaint = compositionLocalOf {
    TextPaint().apply {
        color = Color.Black.toArgb()
        textSize = 23.toFloat().spToPx()
        typeface = Typeface.DEFAULT
        isAntiAlias = true
        isSubpixelText = true
    }
}

@Composable
fun NewReaderTheme(
    themeType: ReaderThemeType,
    textConfig: ReaderTextConfig = ReaderTextConfig(),
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeType) {
        ReaderThemeType.LIGHT -> LightReadingColorScheme
        ReaderThemeType.DARK -> DarkReadingColorScheme
        ReaderThemeType.GREEN -> GreenReadingColorScheme
        ReaderThemeType.YELLOW -> YellowReadingColorScheme
    }

    val readerPaint = LocalReaderPaint.current.apply {
        color = colorScheme.primary.toArgb()
        textSize = textConfig.fontSize.toFloat().spToPx()
    }

    CompositionLocalProvider(
        LocalColorScheme provides colorScheme,
        LocalReaderTextConfig provides textConfig,
        LocalReaderPaint provides readerPaint,
        content = content
    )
}
