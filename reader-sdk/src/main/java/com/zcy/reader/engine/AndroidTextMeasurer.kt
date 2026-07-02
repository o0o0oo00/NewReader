package com.zcy.reader.engine

import android.text.StaticLayout
import android.text.TextPaint

/**
 * Android 平台的文本测量器实现
 * 同时负责换行排版（StaticLayout）和字符宽度计算（带缓存）
 */
class AndroidTextMeasurer(private val textPaint: TextPaint) : TextMeasurer {

    // ==================== 字符宽度缓存 ====================
    private var fullWidth = 0f
    private val halfWidthCache = HashMap<Char, Float>()
    private var lastTextSize = 0f

    // ==================== 性能统计 ====================
    var resolveWidthCount = 0L; private set
    var cacheHitCount = 0L; private set
    var cacheMissCount = 0L; private set

    fun resetStats() {
        resolveWidthCount = 0
        cacheHitCount = 0
        cacheMissCount = 0
    }

    override fun measureChar(c: Char): Float {
        ensureReady()
        resolveWidthCount++
        return if (isFullWidth(c)) {
            cacheHitCount++
            fullWidth
        } else {
            halfWidthCache.getOrPut(c) {
                cacheMissCount++
                val w = FloatArray(1)
                textPaint.getTextWidths(c.toString(), w)
                w[0]
            }
        }
    }

    private fun ensureReady() {
        if (textPaint.textSize == lastTextSize) return
        lastTextSize = textPaint.textSize
        halfWidthCache.clear()
        val w = FloatArray(1)
        textPaint.getTextWidths("汉", w)
        fullWidth = w[0]
    }

    // ==================== TextMeasurer ====================

    override fun measure(
        text: String,
        textSize: Float,
        maxWidth: Int,
        letterSpacing: Float,
    ): TextMeasureResult {
        if (text.isEmpty() || maxWidth <= 0) {
            return TextMeasureResult(
                lineCount = 0,
                lineStarts = intArrayOf(),
                lineEnds = intArrayOf(),
                lineTops = intArrayOf(),
                lineBottoms = intArrayOf(),
                lineLefts = floatArrayOf(),
                lineRights = floatArrayOf(),
                height = 0,
            )
        }

        // 复用实例 textPaint，只调整需要的属性
        val savedSize = textPaint.textSize
        val savedSpacing = textPaint.letterSpacing
        textPaint.textSize = textSize
        textPaint.letterSpacing = letterSpacing

        val layout = StaticLayout.Builder.obtain(
            text, 0, text.length, textPaint, maxWidth
        ).build()

        val lineCount = layout.lineCount
        val lineStarts = IntArray(lineCount)
        val lineEnds = IntArray(lineCount)
        val lineTops = IntArray(lineCount)
        val lineBottoms = IntArray(lineCount)
        val lineLefts = FloatArray(lineCount)
        val lineRights = FloatArray(lineCount)

        for (i in 0 until lineCount) {
            lineStarts[i] = layout.getLineStart(i)
            lineEnds[i] = layout.getLineEnd(i)
            lineTops[i] = layout.getLineTop(i)
            lineBottoms[i] = layout.getLineBottom(i)
            lineLefts[i] = layout.getLineLeft(i)
            lineRights[i] = layout.getLineRight(i)
        }

        val height = if (lineCount > 0) layout.getLineBottom(lineCount - 1) else 0

        // 恢复原始属性
        textPaint.textSize = savedSize
        textPaint.letterSpacing = savedSpacing

        return TextMeasureResult(
            lineCount = lineCount,
            lineStarts = lineStarts,
            lineEnds = lineEnds,
            lineTops = lineTops,
            lineBottoms = lineBottoms,
            lineLefts = lineLefts,
            lineRights = lineRights,
            height = height,
        )
    }

    companion object {
        private fun isFullWidth(c: Char): Boolean {
            val code = c.code
            return code in 0x4E00..0x9FFF ||
                    code in 0x3400..0x4DBF ||
                    code in 0xF900..0xFAFF ||
                    code in 0x20000..0x2A6DF ||
                    code in 0x3000..0x303F ||
                    code in 0xFF00..0xFFEF
        }
    }
}
