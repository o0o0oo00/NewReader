package com.zcy.reader.config

import kotlinx.serialization.Serializable

enum class ReaderThemeType { LIGHT, DARK, GREEN, YELLOW }

enum class ReaderFontFamily { DEFAULT, SERIF, SANS_SERIF, MONOSPACE }

enum class ReaderLineSpacing { COMPACT, NORMAL, RELAXED }

enum class ReadingMode { VERTICAL_SCROLL, HORIZONTAL_PAGE }

enum class LongPressAction { PARAGRAPH, SENTENCE }

val fontSizeList = listOf(15, 17, 19, 21, 23, 25, 27, 29, 32, 36, 40)
val lineSpacingList = listOf(9f, 8.6f, 10.2f, 11.8f, 12.4f, 13f, 14.6f, 16.2f, 21.6f, 19.8f, 19f)
val paragraphSpacingList = listOf(14, 18, 18, 18, 18, 18, 18, 18, 18, 36, 36)
val paddingStartEnd = listOf(12, 13, 14, 15, 16, 17, 18, 20, 22, 24, 26)

@Serializable
data class ReaderTextConfig(
    val fontSizeIndex: Int = 5,
    val paddingIndex: Int = 1,
    val fontFamily: ReaderFontFamily = ReaderFontFamily.DEFAULT,
    val lineSpacingLevel: ReaderLineSpacing = ReaderLineSpacing.NORMAL,
) {
    val fontSize: Int get() = fontSizeList[fontSizeIndex.coerceIn(fontSizeList.indices)]
    val lineSpacing: Float get() = lineSpacingList[fontSizeIndex.coerceIn(lineSpacingList.indices)]
    val paragraphSpacing: Int
        get() = paragraphSpacingList[fontSizeIndex.coerceIn(paragraphSpacingList.indices)]
    val padding: Float get() = paddingStartEnd[paddingIndex.coerceIn(paddingStartEnd.indices)].toFloat()
    val lineSpacingScale: Float
        get() = when (lineSpacingLevel) {
            ReaderLineSpacing.COMPACT -> 0.7f
            ReaderLineSpacing.NORMAL -> 1f
            ReaderLineSpacing.RELAXED -> 1.4f
        }
}

/**
 * 阅读器全部用户设置。该类型可直接被 [com.zcy.reader.state.ReaderStateStore] 持久化。
 */
@Serializable
data class ReaderConfig(
    val theme: ReaderThemeType = ReaderThemeType.LIGHT,
    val brightness: Float = 1f,
    val textConfig: ReaderTextConfig = ReaderTextConfig(),
    val readingMode: ReadingMode = ReadingMode.VERTICAL_SCROLL,
    val longPressAction: LongPressAction = LongPressAction.PARAGRAPH,
    val tapToTurnPages: Boolean = true,
    val showProgress: Boolean = true,
    /** 顶部固定留白（dp），用于给宿主或顶部栏留出空间。 */
    val topFixedPaddingDp: Int = 44,
    /** 底部固定留白（dp），可用于宿主插入广告位。 */
    val bottomAdPaddingDp: Int = 0,
)
