package com.zcy.newreader.ui.theme

import android.view.WindowManager
import androidx.annotation.DrawableRes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import com.zcy.newreader.R
import com.zcy.newreader.ext.screenPair
import com.zcy.newreader.ext.spToPx
import com.zcy.newreader.ui.LocalColorScheme
import com.zcy.newreader.ui.LocalReadingImageScheme
import com.zcy.newreader.ui.LocalScreenPair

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


// 2. 定义阅读器的图标方案（比如切换主题、字体大小、目录等图标）
data class ReadingImageScheme(
    @DrawableRes val themeIcon: Int,
    @DrawableRes val fontIcon: Int,
    @DrawableRes val directoryIcon: Int
)

val LightImageScheme by lazy {
    ReadingImageScheme(
        themeIcon = R.drawable.img_bubble_green17,
        fontIcon = R.drawable.img_bubble_green17,
        directoryIcon = R.drawable.img_bubble_green17
    )
}

val DarkImageScheme by lazy {
    ReadingImageScheme(
        themeIcon = R.drawable.img_bubble_green17,
        fontIcon = R.drawable.img_bubble_green17,
        directoryIcon = R.drawable.img_bubble_green17
    )
}

val YellowImageScheme by lazy {
    ReadingImageScheme(
        themeIcon = R.drawable.img_bubble_green17,
        fontIcon = R.drawable.img_bubble_green17,
        directoryIcon = R.drawable.img_bubble_green17
    )
}

val GreenImageScheme by lazy {
    ReadingImageScheme(
        themeIcon = R.drawable.img_bubble_green17,
        fontIcon = R.drawable.img_bubble_green17,
        directoryIcon = R.drawable.img_bubble_green17
    )
}

enum class ReaderThemeType { LIGHT, DARK, GREEN, YELLOW }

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

    val imageScheme = when (themeType) {
        ReaderThemeType.LIGHT -> LightImageScheme
        ReaderThemeType.DARK -> DarkImageScheme
        ReaderThemeType.GREEN -> GreenImageScheme
        ReaderThemeType.YELLOW -> YellowImageScheme
    }

    val windowManager = LocalContext.current.getSystemService(WindowManager::class.java)
    val screenPair = windowManager.screenPair
    val readerPaint = LocalReaderPaint.current.apply {
        color = colorScheme.primary.toArgb()
        textSize = textConfig.fontSize.toFloat().spToPx()
    }
    CompositionLocalProvider(
        LocalReadingImageScheme provides imageScheme,
        LocalColorScheme provides colorScheme,
        LocalReaderTextConfig provides textConfig,
        LocalScreenPair provides screenPair,
        LocalReaderPaint provides readerPaint,
        content = content
    )

}