package com.zcy.reader.engine

import android.graphics.RectF
import android.text.StaticLayout
import android.text.TextPaint
import com.zcy.reader.config.ReaderTextConfig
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
    textPaint: TextPaint,
    paragraphCommentInfo: List<ParagraphComment> = emptyList(),
    commentedSentenceIndices: Set<Int> = emptySet(),
): List<TextLine> {
    val padding = config.padding.dpToPx()
    val visibleWidth = screenWidth - (padding * 2f)
    val lineSpacing = config.lineSpacing.dpToPx().toInt()
    val paragraphSpacing = config.paragraphSpacing.toFloat().dpToPx().toInt()

    var lineTop = 8f.dpToPx().toInt()
    var baseLine = textPaint.textSize + lineTop
    currentSentence = 0
    val result = mutableListOf<TextLine>()

    paragraphs.forEachIndexed { index, text ->
        if (text.isNotEmpty()) {
            val layout = StaticLayout.Builder.obtain(
                text,
                0,
                text.length,
                textPaint,
                visibleWidth.toInt()
            ).build()
            lineHeight = layout.getLineBottom(0) - layout.getLineTop(0) + lineSpacing
            val lineCount = layout.lineCount
            for (lineIndex in 0 until lineCount) {
                val words = text.substring(
                    layout.getLineStart(lineIndex),
                    layout.getLineEnd(lineIndex)
                )

                val isLastLine = lineIndex == lineCount - 1
                val chars = textChars(
                    isLastLine, words, visibleWidth, textPaint, padding
                )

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

                val endX = if (isLastLine) layout.getLineRight(lineIndex) + padding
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
                        val bh = textPaint.textSize * 0.9f
                        RectF(endX, lineTop.toFloat(), endX + bh * 4f / 3f, lineTop.toFloat() + bh)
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

    return result
}

private fun textChars(
    isLastLine: Boolean,
    words: String,
    visibleWidth: Float,
    textPaint: TextPaint,
    padding: Float,
): List<TextChar> {
    val hasEmoji = words.containsEmoji()
    return if (isLastLine || hasEmoji) {
        getCharsNormal(words, textPaint, padding)
    } else {
        getCharsJustified(words, visibleWidth, textPaint, padding)
    }
}

/**
 * 两端对齐排版（内含 sentenceIndex 分配）
 */
private fun getCharsJustified(
    words: String,
    visibleWidth: Float,
    textPaint: TextPaint,
    padding: Float,
): List<TextChar> {
    val result = mutableListOf<TextChar>()
    val widthsArray = FloatArray(words.length)
    textPaint.getTextWidths(words, widthsArray)
    val desiredWidth = widthsArray.sum()
    val residualWidth: Float = visibleWidth - desiredWidth
    val gap: Float = residualWidth / words.length
    var x = padding
    var x1 = padding
    words.forEachIndexed { index, c ->
        x1 = if (index != words.lastIndex) (x + widthsArray[index] + gap)
        else (x + widthsArray[index])
        val ch = c.toString()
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
    textPaint: TextPaint,
    padding: Float,
): List<TextChar> {
    val widthsArray = FloatArray(words.length)
    textPaint.getTextWidths(words, widthsArray)
    var x = 0f
    words.forEachIndexed { index, _ ->
        x += widthsArray[index]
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
