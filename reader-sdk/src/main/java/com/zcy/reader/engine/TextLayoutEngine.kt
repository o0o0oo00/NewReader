package com.zcy.reader.engine

import android.util.Log
import com.zcy.reader.config.ReaderTextConfig
import com.zcy.reader.engine.PageInfo
import com.zcy.reader.model.FloatRect
import com.zcy.reader.model.ParagraphComment
import com.zcy.reader.model.TextChar
import com.zcy.reader.model.TextLine

val paragraphIndent: String = "　　"

fun String.splitChapter(withIndent: Boolean = false): MutableList<String> {
    val mutableList = mutableListOf<String>()
    val paragraphs = split("\n")
    paragraphs.forEachIndexed { _, str ->
        var paragraph = str.trim {
            it.code <= 0x20 || it == '　'
        }
        val indent = if (withIndent) paragraphIndent else ""
        if (paragraph.isNotEmpty()) {
            paragraph = "$indent$paragraph"
        }
        mutableList.add(paragraph)
    }
    return mutableList
}

var lineHeight = 0
private var currentSentence = 0

/**
 * 排版 + 分页一体化：逐段逐行生成 TextLine，同时跟踪页面边界，
 * 直接返回 [PageInfo] 集合，无需再调用 [PageSplitEngine]。
 *
 * @param screenHeightPx  可用屏幕高度（px）
 * @param topPadding      顶部内边距（px）
 * @param bottomPadding   底部内边距（px）
 * @param firstPageTopPadding 第一页顶部额外预留空间（px），通常用于放置章节标题
 */
fun createTextLines(
    paragraphs: List<String>,
    config: ReaderTextConfig,
    screenInfo: ScreenInfoProvider,
    textMeasurer: TextMeasurer,
    screenHeightPx: Int = 0,
    topPadding: Int = 0,
    bottomPadding: Int = 0,
    firstPageTopPadding: Int = 0,
    paragraphCommentInfo: List<ParagraphComment> = emptyList(),
    commentedSentenceIndices: Set<Int> = emptySet(),
): List<PageInfo> {
    val startTime = System.nanoTime()

    val textSize = config.fontSize.toFloat().spToPx()
    val padding = config.padding.dpToPx()
    val screenWidth = screenInfo.screenWidthPx
    val visibleWidth = screenWidth - (padding * 2f)
    val lineSpacing = config.lineSpacing.dpToPx().toInt()
    val paragraphSpacing = config.paragraphSpacing.toFloat().dpToPx().toInt()

    var lineTop = 8f.dpToPx().toInt()
    var baseLine = textSize + lineTop
    currentSentence = 0

    // ── 页面状态 ──
    val contentHeight = maxOf(0, screenHeightPx - topPadding - bottomPadding)
    var isFirstPage = true
    var pageStartY = 0
    var pageContentHeight = 0
    var pageStartGlobalLineIndex = 0
    val currentLineIndices = mutableListOf<Int>()
    val allLines = mutableListOf<TextLine>()
    val pages = mutableListOf<PageInfo>()
    var globalLineIndex = 0

    fun flushPage() {
        if (currentLineIndices.isEmpty()) return
        val pageLines = currentLineIndices.map { idx ->
            val l = allLines[idx]
            l.copy(
                top = l.top - pageStartY,
                bottom = l.bottom - pageStartY,
                baseLine = l.baseLine - pageStartY,
            )
        }
        pages.add(
            PageInfo(
                lines = pageLines,
                pageIndex = pages.size,
                pageCount = 0,
                startLineGlobalIndex = pageStartGlobalLineIndex,
                endLineGlobalIndex = globalLineIndex - 1,
            )
        )
        currentLineIndices.clear()
        pageStartY = lineTop
        pageContentHeight = 0
        pageStartGlobalLineIndex = globalLineIndex
        isFirstPage = false
    }

    fun addLineToPage(lineHeightPx: Int) {
        val availableHeight = if (isFirstPage) {
            contentHeight - firstPageTopPadding
        } else contentHeight

        if (currentLineIndices.isNotEmpty() && pageContentHeight + lineHeightPx > availableHeight) {
            flushPage()
        }
        pageContentHeight += lineHeightPx
    }

    // ── 逐段排版 ──

    paragraphs.forEachIndexed { index, text ->
        if (text.isNotEmpty()) {
            val measureResult = textMeasurer.measure(text, textSize, visibleWidth.toInt())
            val lineCount = measureResult.lineCount
            if (lineCount == 0) return@forEachIndexed

            lineHeight = (measureResult.lineBottoms[0] - measureResult.lineTops[0]) + lineSpacing

            for (lineIndex in 0 until lineCount) {
                val start = measureResult.lineStarts[lineIndex]
                val end = measureResult.lineEnds[lineIndex]
                val words = text.substring(start, end)

                val isLastLine = lineIndex == lineCount - 1
                val chars = textChars(isLastLine, words, visibleWidth, padding, textMeasurer)

                val endX = if (isLastLine) measureResult.lineRights[lineIndex] + padding
                else screenWidth - padding
                val textLine = TextLine(
                    lineTop,
                    lineTop + lineHeight,
                    endX,
                    isLastLine,
                    words,
                    chars,
                    baseLine,
                    index,
                )
                allLines.add(textLine)
                currentLineIndices.add(globalLineIndex)
                globalLineIndex++

                addLineToPage(lineHeight)

                baseLine += lineHeight
                lineTop += lineHeight
            }

            // 段落级标注：段评匹配（仅末行）+ 句评匹配
            val paragraphComment =
                paragraphCommentInfo.find { it.paragraphIndex == index }
            if (paragraphComment != null && currentLineIndices.isNotEmpty()) {
                val lastLineIdx = currentLineIndices.last()
                val lastLine = allLines[lastLineIdx]
                val patched = lastLine.copy(paragraphComment = paragraphComment)
                val bh = textSize * 0.9f
                val patchedBubble = FloatRect(
                    patched.end, patched.top.toFloat(),
                    patched.end + bh * 4f / 3f, patched.top.toFloat() + bh
                )
                allLines[lastLineIdx] = patched.copy(bubbleRect = patchedBubble)
                // 同步更新 currentLineIndices 中引用的行
                currentLineIndices[currentLineIndices.lastIndex] = lastLineIdx
            }
            if (commentedSentenceIndices.isNotEmpty()) {
                for (lineIdx in currentLineIndices) {
                    for (char in allLines[lineIdx].chars) {
                        if (char.sentenceIndex in commentedSentenceIndices) {
                            char.hasSentenceComment = true
                        }
                    }
                }
            }

            // 段间距
            baseLine += paragraphSpacing
            lineTop += paragraphSpacing
            // 段间距也计入当前页高度
            if (currentLineIndices.isNotEmpty()) {
                pageContentHeight += paragraphSpacing
            }
        }
    }

    // ── 最后一页 ──
    flushPage()

    // 回填每页的 pageCount
    val totalPages = pages.size
    for (i in pages.indices) {
        pages[i] = pages[i].copy(pageCount = totalPages)
    }

    val totalMs = (System.nanoTime() - startTime) / 1_000_000f
    Log.d("TextPerf", "[SDK] total=${totalMs}ms | 段落数=${paragraphs.size}, 总行数=$globalLineIndex, 页数=$totalPages")

    return pages
}

private fun textChars(
    isLastLine: Boolean,
    words: String,
    visibleWidth: Float,
    padding: Float,
    textMeasurer: TextMeasurer,
): List<TextChar> {
    val hasEmoji = words.containsEmoji()
    return if (isLastLine || hasEmoji) {
        getCharsNormal(words, padding, textMeasurer)
    } else {
        getCharsJustified(words, visibleWidth, padding, textMeasurer)
    }
}

/**
 * 两端对齐排版（内含 sentenceIndex 分配）
 */
private fun getCharsJustified(
    words: String,
    visibleWidth: Float,
    padding: Float,
    textMeasurer: TextMeasurer,
): List<TextChar> {
    val len = words.length
    var totalWidth = 0f
    val widths = FloatArray(len)
    for (i in 0 until len) {
        val w = textMeasurer.measureChar(words[i])
        widths[i] = w
        totalWidth += w
    }
    val gap = (visibleWidth - totalWidth) / len
    val result = ArrayList<TextChar>(len)
    var x = padding
    for (i in 0 until len) {
        val x1 = if (i != len - 1) x + widths[i] + gap else x + widths[i]
        val ch = words[i].toString()
        val char = TextChar(ch, x, x1)
        char.sentenceIndex = currentSentence
        if (ch == "。" || ch == "！" || ch == "？" || ch == "…") {
            currentSentence++
        }
        result.add(char)
        x = x1
    }
    return result
}

/**
 * 自然排版（整行一个 TextChar，内含 sentenceIndex 分配）
 */
private fun getCharsNormal(
    words: String,
    padding: Float,
    textMeasurer: TextMeasurer,
): List<TextChar> {
    var x = 0f
    for (c in words) {
        x += textMeasurer.measureChar(c)
    }
    val char = TextChar(words, padding, x + padding)
    char.sentenceIndex = currentSentence
    for (ch in words) {
        if (ch == '。' || ch == '！' || ch == '？' || ch == '…') {
            currentSentence++
        }
    }
    return listOf(char)
}

/** 检测是否包含代理对（emoji 等补充平面字符），有则不能逐字拆分 */
fun String.containsEmoji(): Boolean {
    for (ch in this) {
        if (Character.isSurrogate(ch)) return true
    }
    return false
}
