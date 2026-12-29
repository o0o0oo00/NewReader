package com.zcy.reader.engine

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer as ComposeTextMeasurerApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import com.zcy.reader.config.ReaderFontFamily
import kotlin.math.roundToInt

@Composable
internal actual fun rememberReaderTextMeasurer(): TextMeasurer {
    val composeMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(composeMeasurer, density) { ComposeTextMeasurer(composeMeasurer, density) }
}

/** JVM/Desktop 实现：使用 Compose 公共文本 API（Skia 段落排版）。 */
internal class ComposeTextMeasurer(
    private val textMeasurer: ComposeTextMeasurerApi,
    private val density: Density,
) : TextMeasurer {

    private var lastTextSize = -1f
    private var lastFontFamily: ReaderFontFamily? = null
    private val charWidths = HashMap<Char, Float>()

    private fun style(textSizePx: Float, fontFamily: ReaderFontFamily): TextStyle = with(density) {
        TextStyle(fontSize = textSizePx.toSp(), fontFamily = fontFamilyOf(fontFamily))
    }

    private fun fontFamilyOf(fontFamily: ReaderFontFamily): FontFamily = when (fontFamily) {
        ReaderFontFamily.DEFAULT -> FontFamily.Default
        ReaderFontFamily.SERIF -> FontFamily.Serif
        ReaderFontFamily.SANS_SERIF -> FontFamily.SansSerif
        ReaderFontFamily.MONOSPACE -> FontFamily.Monospace
    }

    override fun measure(
        text: String,
        textSize: Float,
        maxWidth: Int,
        letterSpacing: Float,
        fontFamily: ReaderFontFamily,
    ): TextMeasureResult {
        if (text.isEmpty() || maxWidth <= 0) return EMPTY_RESULT
        if (textSize != lastTextSize || fontFamily != lastFontFamily) {
            lastTextSize = textSize
            lastFontFamily = fontFamily
            charWidths.clear()
        }
        val layout = textMeasurer.measure(
            text = AnnotatedString(text),
            style = style(textSize, fontFamily).copy(letterSpacing = with(density) { letterSpacing.toSp() }),
            overflow = TextOverflow.Clip,
            softWrap = true,
            maxLines = Int.MAX_VALUE,
            constraints = Constraints(maxWidth = maxWidth),
        )
        val lineCount = layout.lineCount
        val starts = IntArray(lineCount)
        val ends = IntArray(lineCount)
        val tops = IntArray(lineCount)
        val bottoms = IntArray(lineCount)
        val lefts = FloatArray(lineCount)
        val rights = FloatArray(lineCount)
        for (i in 0 until lineCount) {
            starts[i] = layout.getLineStart(i)
            ends[i] = layout.getLineEnd(i, visibleEnd = true)
            tops[i] = layout.getLineTop(i).roundToInt()
            bottoms[i] = layout.getLineBottom(i).roundToInt()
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
            height = layout.size.height,
        )
    }

    override fun measureChar(c: Char, fontFamily: ReaderFontFamily): Float {
        if (lastTextSize <= 0f) return 0f
        if (fontFamily != lastFontFamily) {
            lastFontFamily = fontFamily
            charWidths.clear()
        }
        return charWidths.getOrPut(c) {
            val layout = textMeasurer.measure(
                text = AnnotatedString(c.toString()),
                style = style(lastTextSize, fontFamily),
                overflow = TextOverflow.Clip,
                softWrap = false,
                maxLines = 1,
            )
            if (layout.lineCount == 0) 0f
            else (layout.getLineRight(0) - layout.getLineLeft(0)).coerceAtLeast(0f)
        }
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
    }
}
