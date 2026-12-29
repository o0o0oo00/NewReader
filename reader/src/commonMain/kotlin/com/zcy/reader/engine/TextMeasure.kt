package com.zcy.reader.engine

import com.zcy.reader.config.ReaderFontFamily

/** 一次文本测量的结果，行号与字符索引均对应传入的原始文本。 */
data class TextMeasureResult(
    val lineCount: Int,
    val lineStarts: IntArray,
    val lineEnds: IntArray,
    val lineTops: IntArray,
    val lineBottoms: IntArray,
    val lineLefts: FloatArray,
    val lineRights: FloatArray,
    val height: Int,
) {
    fun getLineText(text: String, lineIndex: Int): String {
        if (lineIndex !in 0 until lineCount) return ""
        return text.substring(lineStarts[lineIndex], lineEnds[lineIndex])
    }

    fun getLineWidth(lineIndex: Int): Float {
        if (lineIndex !in 0 until lineCount) return 0f
        return lineRights[lineIndex] - lineLefts[lineIndex]
    }
}

/**
 * 平台文本测量器：换行位置与单字宽度。
 * Android 使用 StaticLayout，Desktop 使用 Compose TextMeasurer。
 */
interface TextMeasurer {
    /**
     * 测量文本在 [maxWidth] 像素宽度内的换行结果。
     * @param textSize 字号（px）
     */
    fun measure(
        text: String,
        textSize: Float,
        maxWidth: Int,
        letterSpacing: Float = 0f,
        fontFamily: ReaderFontFamily = ReaderFontFamily.DEFAULT,
    ): TextMeasureResult

    /** 测量单个字符的宽度（px），字号沿用最近一次 [measure] 的 textSize。 */
    fun measureChar(c: Char, fontFamily: ReaderFontFamily = ReaderFontFamily.DEFAULT): Float
}
