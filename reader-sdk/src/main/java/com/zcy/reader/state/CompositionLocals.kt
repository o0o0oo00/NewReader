package com.zcy.reader.state

import android.graphics.Typeface
import android.text.TextPaint
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.zcy.reader.config.ReaderConfig
import com.zcy.reader.engine.spToPx

/**
 * 阅读器的 CompositionLocal 定义
 * 通过 CompositionLocalProvider 提供，子 Composable 用 [LocalReaderConfig]、[LocalReaderPaint] 读取
 */
val LocalReaderConfig = compositionLocalOf { ReaderConfig() }
val LocalReaderPaint = compositionLocalOf {
    TextPaint().apply {
        color = Color.Black.toArgb()
        textSize = 23.toFloat().spToPx()
        typeface = Typeface.DEFAULT
        isAntiAlias = true
        isSubpixelText = true
    }
}
