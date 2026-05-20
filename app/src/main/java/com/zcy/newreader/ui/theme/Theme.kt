package com.zcy.newreader.ui.theme

import androidx.annotation.DrawableRes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import com.zcy.newreader.R
import com.zcy.newreader.ui.LocalReadingImageScheme

// 1. 定义阅读器的配色方案
val LightReadingColorScheme = lightColorScheme(
    primary = Color(0xFF6200EE),          // 强调色
    background = Color.White,             // 阅读器背景色
    surface = Color(0xFFF5F5F5),          // 卡片或工具栏背景
    onBackground = Color.Black,           // 默认文本颜色
    onSurface = Color.DarkGray            // 次要文本颜色
)

val DarkReadingColorScheme = darkColorScheme(
    primary = Color(0xFFBB86FC),
    background = Color(0xFF121212),
    surface = Color(0xFF1E1E1E),
    onBackground = Color.White,
    onSurface = Color.LightGray
)

val EyeCareColorScheme = lightColorScheme(
    primary = Color(0xFF8D6E63),
    background = Color(0xFFFFF8E1),       // 护眼羊皮纸色
    surface = Color(0xFFFFF0C2),
    onBackground = Color(0xFF4E342E),
    onSurface = Color(0xFF5D4037)
)

// 2. 定义阅读器的图标方案（比如切换主题、字体大小、目录等图标）
data class ReadingImageScheme(
    @DrawableRes val themeIcon: Int,
    @DrawableRes val fontIcon: Int,
    @DrawableRes val directoryIcon: Int
)

val LightImageScheme = ReadingImageScheme(
    themeIcon = R.drawable.img_bubble_green17,
    fontIcon = R.drawable.img_bubble_green17,
    directoryIcon = R.drawable.img_bubble_green17
)

val DarkImageScheme = ReadingImageScheme(
    themeIcon = R.drawable.img_bubble_green17,
    fontIcon = R.drawable.img_bubble_green17,
    directoryIcon = R.drawable.img_bubble_green17
)
// ... 可继续定义护眼模式的图标

enum class ReaderThemeType { LIGHT, DARK, EYE_CARE }

@Composable
fun NewReaderTheme(
    themeType: ReaderThemeType,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeType) {
        ReaderThemeType.LIGHT -> LightReadingColorScheme
        ReaderThemeType.DARK -> DarkReadingColorScheme
        ReaderThemeType.EYE_CARE -> EyeCareColorScheme
    }

    val imageScheme = when (themeType) {
        ReaderThemeType.LIGHT -> LightImageScheme
        ReaderThemeType.DARK -> DarkImageScheme
        ReaderThemeType.EYE_CARE -> LightImageScheme // 举例：护眼模式复用浅色图标
    }
    CompositionLocalProvider(LocalReadingImageScheme provides imageScheme,content = content)

}