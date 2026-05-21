package com.zcy.newreader.ui.theme

import android.graphics.Typeface
import android.text.TextPaint
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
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
    val fontSizeIndex: Int = 5
) {
    val fontSize: Int get() = fontSizeList[fontSizeIndex.coerceIn(fontSizeList.indices)]
    val lineSpacing: Float get() = lineSpacingList[fontSizeIndex.coerceIn(lineSpacingList.indices)]
    val paragraphSpacing: Int
        get() = paragraphSpacingList[fontSizeIndex.coerceIn(
            paragraphSpacingList.indices
        )]
}

val LocalReaderTextConfig = compositionLocalOf { ReaderTextConfig() }

val LocalReaderPaint =
    compositionLocalOf { TextPaint().apply {
        color = Color.Black.toArgb()
        textSize = 23.toFloat().spToPx()
        typeface = Typeface.DEFAULT
        isAntiAlias = true
        isSubpixelText = true
    } }
