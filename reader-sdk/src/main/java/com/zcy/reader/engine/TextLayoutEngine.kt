package com.zcy.reader.engine

import android.text.StaticLayout
import android.text.TextPaint
import com.zcy.reader.config.ReaderTextConfig
import com.zcy.reader.model.ParagraphCommentCount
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

fun createTextLines(
    paragraphs: List<String>,
    config: ReaderTextConfig,
    textPaint: TextPaint,
): List<TextLine> {
    val padding = config.padding.dpToPx()
    val visibleWidth = screenWidth - (padding * 2f)
    val lineSpacing = config.lineSpacing.dpToPx().toInt()
    val paragraphSpacing = config.paragraphSpacing.toFloat().dpToPx().toInt()

    var lineTop = 8f.dpToPx().toInt()
    var baseLine = textPaint.textSize + lineTop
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
                val pcc = if (isLastLine) ParagraphCommentCount.newInstance() else null
                val chars = textChars(
                    isLastLine, words, visibleWidth, textPaint
                )

                val textLine = TextLine(
                    lineTop,
                    lineTop + lineHeight,
                    if (isLastLine) layout.getLineRight(lineIndex) + padding
                    else screenWidth - padding,
                    isLastLine,
                    words,
                    chars,
                    baseLine,
                    index,
                    pcc
                )
                result.add(textLine)
                baseLine += lineHeight
                lineTop += lineHeight
            }
            baseLine += paragraphSpacing
            lineTop += paragraphSpacing
        }
    }

    // 逐字扫描，按句子结束标记（。！？…）给每个 TextChar 分配自增 sentenceIndex
    var currentSentence = 0
    for (line in result) {
        for (char in line.chars) {
            char.sentenceIndex = currentSentence
            for (ch in char.char) {
                if (ch == '。' || ch == '！' || ch == '？' || ch == '…') {
                    currentSentence++
                }
            }
        }
    }

    return result
}

private fun textChars(
    isLastLine: Boolean,
    words: String,
    visibleWidth: Float,
    textPaint: TextPaint
): List<TextChar> {
    val hasEmoji = words.containsEmoji()
    return if (isLastLine || hasEmoji) {
        getCharsNormal(words, textPaint)
    } else {
        getChars(words, visibleWidth, textPaint)
    }
}

/**
 * 两端对齐排版
 */
private fun getChars(
    words: String,
    visibleWidth: Float,
    textPaint: TextPaint
): List<TextChar> {
    val result = mutableListOf<TextChar>()
    val widthsArray = FloatArray(words.length)
    textPaint.getTextWidths(words, widthsArray)
    val desiredWidth = widthsArray.sum()
    val residualWidth: Float = visibleWidth - desiredWidth
    val gap: Float = residualWidth / words.length
    var x = 0f
    var x1 = 0f
    words.forEachIndexed { index, c ->
        x1 = if (index != words.lastIndex) (x + widthsArray[index] + gap)
              else (x + widthsArray[index])
        result.add(TextChar(c.toString(), x, x1))
        x = x1
    }
    return result
}

/**
 * 自然排版（整行作为一个 TextChar 片段）
 */
private fun getCharsNormal(
    words: String,
    textPaint: TextPaint
): List<TextChar> {
    val widthsArray = FloatArray(words.length)
    textPaint.getTextWidths(words, widthsArray)
    var x = 0f
    words.forEachIndexed { index, _ ->
        x += widthsArray[index]
    }
    return listOf(TextChar(words, 0f, x))
}

fun String.containsEmoji(): Boolean {
    val r2 = Regex("[\\p{So}\\p{Sk}\\p{Sm}\\p{Sc}\\p{S}\\p{Cf}\\p{Cs}]")
    return r2.containsMatchIn(this)
}
