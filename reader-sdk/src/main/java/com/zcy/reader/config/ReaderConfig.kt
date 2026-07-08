package com.zcy.reader.config

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily

enum class ReaderThemeType { LIGHT, DARK, GREEN, YELLOW }

enum class PageFlipAnimation {
    NONE,
    SLIDE,
    COVER
}

enum class LongPressAction { PARAGRAPH, SENTENCE }

/**
 * 阅读器统一配置，聚合所有用户可调设置项
 */
data class ReaderConfig(
    // 主题 & 外观
    val theme: ReaderThemeType = ReaderThemeType.LIGHT,
    val backgroundColor: Color? = null,
    val brightness: Float = 1f,

    // 文字
    val textConfig: ReaderTextConfig = ReaderTextConfig(),
    val fontFamily: FontFamily? = null,

    // 阅读模式
    val readingMode: ReadingMode = ReadingMode.VERTICAL_SCROLL,
    val pageFlipAnimation: PageFlipAnimation = PageFlipAnimation.SLIDE,

    // 长按操作
    val longPressAction: LongPressAction = LongPressAction.PARAGRAPH,

    // 辅助
    val autoScrollSpeed: Int = 0,
    val showProgress: Boolean = true,
    val traditionalChinese: Boolean = false,

    // 页面内边距（dp）
    val topFixedPaddingDp: Int = 44,   // 常驻顶部区域（小标题等）
    val bottomAdPaddingDp: Int = 0,   // 底部广告区域
)
