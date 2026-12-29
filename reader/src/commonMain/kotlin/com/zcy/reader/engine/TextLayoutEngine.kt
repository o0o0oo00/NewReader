package com.zcy.reader.engine

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zcy.reader.config.ReaderFontFamily
import com.zcy.reader.config.ReaderTextConfig
import com.zcy.reader.model.FloatRect
import com.zcy.reader.model.PageInfo
import com.zcy.reader.model.ParagraphComment
import com.zcy.reader.model.TextChar
import com.zcy.reader.model.TextLine
import kotlin.math.roundToInt

/** 第一页为章节标题预留的高度（dp）。 */
internal const val CHAPTER_TITLE_AREA_DP = 52

private const val START_GAP_DP = 8
private const val PARAGRAPH_INDENT = "\u3000\u3000"

/** 将正文按换行符拆成段落并去掉首尾空白，保留空行以维持段落下标对应关系。 */
fun splitParagraphs(content: String): List<String> =
    content.split('\n').map { it.trim { ch -> ch.code <= 0x20 || ch == '\u3000' } }

/**
 * 将一章正文排版并分页。
 *
 * 纯函数：不读写任何全局状态，结果只取决于入参与 [measurer]，便于单测与多端复用。
 * 返回的每页坐标均为页面内坐标：正文从 `topPaddingPx + START_GAP_DP` 开始，
 * 第一页额外下移 [firstPageTopPaddingPx] 给章节标题留位。
 */
fun layoutPages(
    content: String,
    textConfig: ReaderTextConfig,
    measurer: TextMeasurer,
    density: Density,
    viewportWidthPx: Int,
    viewportHeightPx: Int,
    topPaddingPx: Int = 0,
    bottomPaddingPx: Int = 0,
    firstPageTopPaddingPx: Int = 0,
    paragraphComments: List<ParagraphComment> = emptyList(),
    commentedSentenceIndices: Set<Int> = emptySet(),
): List<PageInfo> {
    if (viewportWidthPx <= 0 || viewportHeightPx <= 0) return emptyList()

    val textSizePx = with(density) { textConfig.fontSize.toFloat().sp.toPx() }
    val paddingPx = with(density) { textConfig.padding.dp.toPx() }
    val lineSpacingPx = with(density) { textConfig.lineSpacing.dp.toPx() } * textConfig.lineSpacingScale
    val paragraphSpacingPx = with(density) { textConfig.paragraphSpacing.dp.toPx() } * textConfig.lineSpacingScale
    val startGapPx = with(density) { START_GAP_DP.dp.toPx() }
    val fontFamily = textConfig.fontFamily

    val visibleWidth = viewportWidthPx - paddingPx * 2f
    val contentBottom = viewportHeightPx - bottomPaddingPx
    if (visibleWidth <= 0f || contentBottom <= topPaddingPx) return emptyList()

    val paragraphs = splitParagraphs(content)
    val lineHeightPx = measureLineHeight(paragraphs, textSizePx, visibleWidth, lineSpacingPx, fontFamily, measurer)

    val commentByParagraph = paragraphComments.associateBy { it.paragraphIndex }
    val pages = mutableListOf<PageInfo>()
    var pageLines = mutableListOf<TextLine>()
    var globalLineIndex = 0
    var pageStartGlobalIndex = 0
    var currentTop = topPaddingPx + startGapPx + firstPageTopPaddingPx
    val sentenceCounter = SentenceCounter()

    fun finishPage() {
        if (pageLines.isEmpty()) return
        pages.add(
            PageInfo(
                lines = pageLines.toList(),
                pageIndex = pages.size,
                pageCount = 0,
                startLineGlobalIndex = pageStartGlobalIndex,
                endLineGlobalIndex = globalLineIndex - 1,
            )
        )
        pageLines = mutableListOf()
        pageStartGlobalIndex = globalLineIndex
        currentTop = topPaddingPx + startGapPx
    }

    paragraphs.forEachIndexed { paragraphIndex, paragraph ->
        if (paragraph.isEmpty()) return@forEachIndexed
        val displayText = PARAGRAPH_INDENT + paragraph
        val result = measurer.measure(displayText, textSizePx, visibleWidth.toInt(), fontFamily = fontFamily)
        if (result.lineCount == 0) return@forEachIndexed

        for (lineIndex in 0 until result.lineCount) {
            if (pageLines.isNotEmpty() && currentTop + lineHeightPx > contentBottom + 0.5f) {
                finishPage()
            }
            val start = result.lineStarts[lineIndex]
            val end = result.lineEnds[lineIndex]
            if (start < 0 || end > displayText.length || start >= end) continue
            val words = displayText.substring(start, end)
            val isLastLine = lineIndex == result.lineCount - 1
            val chars = buildChars(
                words = words,
                justify = !isLastLine,
                visibleWidth = visibleWidth,
                paddingPx = paddingPx,
                measurer = measurer,
                counter = sentenceCounter,
                commentedSentenceIndices = commentedSentenceIndices,
                fontFamily = fontFamily,
            )
            if (chars.isEmpty()) continue

            val top = currentTop.roundToInt()
            val bottom = (currentTop + lineHeightPx).roundToInt()
            pageLines.add(
                TextLine(
                    top = top,
                    bottom = bottom,
                    end = chars.last().end,
                    isParagraphLastLine = isLastLine,
                    text = words,
                    chars = chars,
                    baseLine = top + textSizePx,
                    paragraphIndex = paragraphIndex,
                )
            )
            globalLineIndex++
            currentTop += lineHeightPx
        }

        val comment = commentByParagraph[paragraphIndex]
        if (comment != null && pageLines.isNotEmpty()) {
            val lastIndex = pageLines.lastIndex
            val lastLine = pageLines[lastIndex]
            val bubbleHeight = textSizePx
            val bubbleWidth = bubbleHeight * 4f / 3f
            val maxLeft = (viewportWidthPx - paddingPx - bubbleWidth).coerceAtLeast(paddingPx)
            val left = lastLine.end.coerceAtMost(maxLeft)
            pageLines[lastIndex] = lastLine.copy(
                paragraphComment = comment,
                bubbleRect = FloatRect(
                    left = left,
                    top = lastLine.top.toFloat(),
                    right = left + bubbleWidth,
                    bottom = lastLine.top + bubbleHeight,
                ),
            )
        }
        currentTop += paragraphSpacingPx
    }

    finishPage()

    val totalPages = pages.size
    return pages.map { page -> page.copy(pageCount = totalPages) }
}

private fun measureLineHeight(
    paragraphs: List<String>,
    textSizePx: Float,
    visibleWidth: Float,
    lineSpacingPx: Float,
    fontFamily: ReaderFontFamily,
    measurer: TextMeasurer,
): Float {
    for (paragraph in paragraphs) {
        if (paragraph.isEmpty()) continue
        val result = measurer.measure(
            PARAGRAPH_INDENT + paragraph,
            textSizePx,
            visibleWidth.toInt(),
            fontFamily = fontFamily,
        )
        if (result.lineCount > 0) {
            val measured = (result.lineBottoms[0] - result.lineTops[0]) + lineSpacingPx
            if (measured > 0f) return measured
        }
    }
    return textSizePx * 1.4f + lineSpacingPx
}

private class SentenceCounter {
    var value: Int = 0

    fun next(): Int = value

    fun onChar(ch: String) {
        if (ch == "。" || ch == "！" || ch == "？" || ch == "…") value++
    }
}

private fun buildChars(
    words: String,
    justify: Boolean,
    visibleWidth: Float,
    paddingPx: Float,
    measurer: TextMeasurer,
    counter: SentenceCounter,
    commentedSentenceIndices: Set<Int>,
    fontFamily: ReaderFontFamily,
): List<TextChar> {
    if (words.isEmpty()) return emptyList()

    if (words.containsSurrogate()) {
        var width = 0f
        for (ch in words) width += measurer.measureChar(ch, fontFamily)
        val synthetic = TextChar(words, paddingPx, paddingPx + width)
        synthetic.sentenceIndex = counter.next()
        for (ch in words) counter.onChar(ch.toString())
        synthetic.hasSentenceComment = synthetic.sentenceIndex in commentedSentenceIndices
        return listOf(synthetic)
    }

    val widths = FloatArray(words.length) { measurer.measureChar(words[it], fontFamily) }
    val chars = ArrayList<TextChar>(words.length)
    if (justify && words.length > 1) {
        val totalWidth = widths.sum()
        val gap = (visibleWidth - totalWidth) / words.length
        var x = paddingPx
        for (i in words.indices) {
            val right = if (i != words.length - 1) x + widths[i] + gap else x + widths[i]
            val ch = words[i].toString()
            val textChar = TextChar(ch, x, right)
            textChar.sentenceIndex = counter.next()
            counter.onChar(ch)
            textChar.hasSentenceComment = textChar.sentenceIndex in commentedSentenceIndices
            chars.add(textChar)
            x = right
        }
    } else {
        var x = paddingPx
        for (i in words.indices) {
            val ch = words[i].toString()
            val textChar = TextChar(ch, x, x + widths[i])
            textChar.sentenceIndex = counter.next()
            counter.onChar(ch)
            textChar.hasSentenceComment = textChar.sentenceIndex in commentedSentenceIndices
            chars.add(textChar)
            x += widths[i]
        }
    }
    return chars
}

/** 是否包含代理对（emoji 等补充平面字符）。 */
fun String.containsSurrogate(): Boolean = any { it.isSurrogate() }
