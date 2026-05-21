package com.zcy.newreader.ui.theme

import androidx.compose.runtime.compositionLocalOf
import com.zcy.newreader.ext.dpToPx
import com.zcy.newreader.ext.spToPx

val fontSizeList = listOf<Int>(15, 17, 19, 21, 23, 25, 27, 29, 32, 36, 40)
val titleFontSizeList = listOf<Int>(21, 23, 25, 27, 29, 31, 33, 36, 37, 40, 44)
val lineSpacingList =
    listOf<Float>(9f, 8.6f, 10.2f, 11.8f, 12.4f, 13f, 14.6f, 16.2f, 21.6f, 19.8f, 19f)
val letterSpacingList =
    listOf<Float>(0.01f, 0.01f, 0.1f, 0.01f, 0.01f, 0.01f, 0.01f, 0.01f, 0.01f, 0.01f, 0.03f)
val titleSpacingList =
    listOf<Float>(15.8f, 15.4f, 15f, 14.6f, 14.2f, 13.8f, 13.4f, 15f, 16.6f, 17f, 18.2f)
val paragraphSpacingList = listOf<Int>(14, 18, 18, 18, 18, 18, 18, 18, 18, 36, 36)

data class ReaderTextConfig(
    val fontSizeIndex: Int = 5,
    val lineSpacingIndex: Int = 5,
    val letterSpacingIndex: Int = 5,
    val paragraphSpacingIndex: Int = 5
) {
    val fontSize: Int get() = fontSizeList[fontSizeIndex.coerceIn(fontSizeList.indices)]
    val lineSpacing: Float get() = lineSpacingList[lineSpacingIndex.coerceIn(lineSpacingList.indices)]
    val letterSpacing: Float get() = letterSpacingList[letterSpacingIndex.coerceIn(letterSpacingList.indices)]
    val paragraphSpacing: Int get() = paragraphSpacingList[paragraphSpacingIndex.coerceIn(paragraphSpacingList.indices)]
}

data class TextLayoutConfig(
    val fontSizePx: Float,
    val lineSpacingPx: Float,
    val paragraphSpacingPx: Int
)

fun ReaderTextConfig.toTextLayoutConfig() = TextLayoutConfig(
    fontSizePx = fontSize.toFloat().spToPx(),
    lineSpacingPx = lineSpacing.dpToPx(),
    paragraphSpacingPx = (paragraphSpacing.toFloat().dpToPx()).toInt()
)

val LocalReaderTextConfig = compositionLocalOf { ReaderTextConfig() }
