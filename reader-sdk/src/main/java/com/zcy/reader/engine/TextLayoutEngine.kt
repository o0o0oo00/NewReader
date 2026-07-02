package com.zcy.reader.engine

import android.util.Log
import com.zcy.reader.config.ReaderTextConfig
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

fun createTextLines(
    paragraphs: List<String>,
    config: ReaderTextConfig,
    screenInfo: ScreenInfoProvider,
    textMeasurer: TextMeasurer,
    paragraphCommentInfo: List<ParagraphComment> = emptyList(),
    commentedSentenceIndices: Set<Int> = emptySet(),
): List<TextLine> {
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
    val result = mutableListOf<TextLine>()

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

                // 嵌入段评匹配
                val paragraphComment =
                    if (isLastLine) paragraphCommentInfo.find { it.paragraphIndex == index } else null
                // 嵌入句评匹配到每个 TextChar（chars 已分配 sentenceIndex）
                if (commentedSentenceIndices.isNotEmpty()) {
                    for (char in chars) {
                        if (char.sentenceIndex in commentedSentenceIndices) {
                            char.hasSentenceComment = true
                        }
                    }
                }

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
                    paragraphComment = paragraphComment,
                    bubbleRect = if (paragraphComment != null) {
                        val bh = textSize * 0.9f
                        FloatRect(endX, lineTop.toFloat(), endX + bh * 4f / 3f, lineTop.toFloat() + bh)
                    } else null,
                )
                result.add(textLine)
                baseLine += lineHeight
                lineTop += lineHeight
            }
            baseLine += paragraphSpacing
            lineTop += paragraphSpacing
        }
    }

    val totalMs = (System.nanoTime() - startTime) / 1_000_000f
    Log.d("TextPerf", "[SDK] total=${totalMs}ms | 段落数=${paragraphs.size}, 总行数=${result.size}")

    return result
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
