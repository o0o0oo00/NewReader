package com.zcy.reader.engine

import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.zcy.reader.config.ReaderFontFamily

@Composable
internal actual fun rememberReaderTextMeasurer(): TextMeasurer = remember { AndroidTextMeasurer() }

/** Android 平台实现：StaticLayout 负责换行，TextPaint 负责单字宽度。 */
internal class AndroidTextMeasurer : TextMeasurer {

    private val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        isSubpixelText = true
    }
    private var widthsTextSize = -1f
    private var lastFontFamily: ReaderFontFamily? = null
    private var fullWidth = 0f
    private val charWidths = HashMap<Char, Float>()

    override fun measure(
        text: String,
        textSize: Float,
        maxWidth: Int,
        letterSpacing: Float,
        fontFamily: ReaderFontFamily,
    ): TextMeasureResult {
        if (text.isEmpty() || maxWidth <= 0) return EMPTY_RESULT

        if (textSize != widthsTextSize || fontFamily != lastFontFamily) {
            widthsTextSize = textSize
            lastFontFamily = fontFamily
            paint.typeface = typefaceFor(fontFamily)
            charWidths.clear()
            fullWidth = 0f
        }
        paint.textSize = textSize
        paint.letterSpacing = letterSpacing

        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, maxWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .build()

        val lineCount = layout.lineCount
        val starts = IntArray(lineCount)
        val ends = IntArray(lineCount)
        val tops = IntArray(lineCount)
        val bottoms = IntArray(lineCount)
        val lefts = FloatArray(lineCount)
        val rights = FloatArray(lineCount)
        for (i in 0 until lineCount) {
            starts[i] = layout.getLineStart(i)
            ends[i] = layout.getLineEnd(i)
            tops[i] = layout.getLineTop(i)
            bottoms[i] = layout.getLineBottom(i)
            lefts[i] = layout.getLineLeft(i)
            rights[i] = layout.getLineRight(i)
        }
        return TextMeasureResult(
            lineCount = lineCount,
            lineStarts = starts,
            lineEnds = ends,
            lineTops = tops,
            lineBottoms = bottoms,
            lineLefts = lefts,
            lineRights = rights,
            height = if (lineCount > 0) layout.getLineBottom(lineCount - 1) else 0,
        )
    }

    override fun measureChar(c: Char, fontFamily: ReaderFontFamily): Float {
        if (widthsTextSize <= 0f) return 0f
        if (fontFamily != lastFontFamily) {
            lastFontFamily = fontFamily
            paint.typeface = typefaceFor(fontFamily)
            charWidths.clear()
            fullWidth = 0f
        }
        if (isFullWidth(c)) {
            if (fullWidth == 0f) {
                val w = FloatArray(1)
                paint.getTextWidths("汉", w)
                fullWidth = w[0]
            }
            return fullWidth
        }
        return charWidths.getOrPut(c) {
            val w = FloatArray(1)
            paint.getTextWidths(c.toString(), w)
            w[0]
        }
    }

    private fun typefaceFor(fontFamily: ReaderFontFamily): Typeface = when (fontFamily) {
        ReaderFontFamily.DEFAULT -> Typeface.DEFAULT
        ReaderFontFamily.SERIF -> Typeface.create("serif", Typeface.NORMAL)
        ReaderFontFamily.SANS_SERIF -> Typeface.create("sans-serif", Typeface.NORMAL)
        ReaderFontFamily.MONOSPACE -> Typeface.create("monospace", Typeface.NORMAL)
    }

    private companion object {
        val EMPTY_RESULT = TextMeasureResult(
            lineCount = 0,
            lineStarts = IntArray(0),
            lineEnds = IntArray(0),
            lineTops = IntArray(0),
            lineBottoms = IntArray(0),
            lineLefts = FloatArray(0),
            lineRights = FloatArray(0),
            height = 0,
        )

        fun isFullWidth(c: Char): Boolean {
            val code = c.code
            return code in 0x4E00..0x9FFF ||
                code in 0x3400..0x4DBF ||
                code in 0xF900..0xFAFF ||
                code in 0x3000..0x303F ||
                code in 0xFF00..0xFFEF
        }
    }
}
