package com.zcy.reader.engine

import android.graphics.RectF
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Log
import com.zcy.reader.config.ReaderTextConfig
import com.zcy.reader.model.ParagraphComment
import com.zcy.reader.model.TextChar
import com.zcy.reader.model.TextLine

// ==================== 字符宽度缓存 ====================
private var fullWidth = 0f
private val halfWidthCache = HashMap<Char, Float>()
private var lastTextSize = 0f

// ==================== 性能统计 ====================
private var perfTextCharsTime = 0L
private var perfGetCharsTime = 0L
private var perfGetCharsNormalTime = 0L
private var perfResolveWidthCount = 0
private var cacheHitCount = 0
private var cacheMissCount = 0

private fun isFullWidth(c: Char): Boolean {
    val code = c.code
    return code in 0x4E00..0x9FFF ||
            code in 0x3400..0x4DBF ||
            code in 0xF900..0xFAFF ||
            code in 0x20000..0x2A6DF ||
            code in 0x3000..0x303F ||
            code in 0xFF00..0xFFEF
}

private fun ensureWidthCacheReady(textPaint: TextPaint) {
    if (textPaint.textSize == lastTextSize) return
    lastTextSize = textPaint.textSize
    halfWidthCache.clear()
    val w = FloatArray(1)
    textPaint.getTextWidths("汉", w)
    fullWidth = w[0]
}

private fun resolveCharWidth(c: Char, textPaint: TextPaint): Float {
    perfResolveWidthCount++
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
    // 重置统计
    perfTextCharsTime = 0L
    perfGetCharsTime = 0L
    perfGetCharsNormalTime = 0L
    perfResolveWidthCount = 0
    cacheHitCount = 0
    cacheMissCount = 0

    val startTime = System.nanoTime()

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

    val totalMs = (System.nanoTime() - startTime) / 1_000_000f
    Log.d("TextPerf", "[SDK] total=${totalMs}ms | textChars=${perfTextCharsTime / 1_000_000f}ms (justified=${perfGetCharsTime / 1_000_000f}ms, normal=${perfGetCharsNormalTime / 1_000_000f}ms) | resolveCharWidth调用=${perfResolveWidthCount}次 (全角缓存命中=${cacheHitCount}, 半角缓存命中=${cacheMissCount}) | 段落数=${paragraphs.size}, 总行数=${result.size}")

    return result
}

private fun textChars(
    isLastLine: Boolean,
    words: String,
    visibleWidth: Float,
    textPaint: TextPaint,
    padding: Float,
): List<TextChar> {
    val start = System.nanoTime()
    val hasEmoji = words.containsEmoji()
    val chars = if (isLastLine || hasEmoji) {
        getCharsNormal(words, textPaint, padding)
    } else {
        getCharsJustified(words, visibleWidth, textPaint, padding)
    }
    perfTextCharsTime += System.nanoTime() - start
    return chars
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
    val start = System.nanoTime()
    ensureWidthCacheReady(textPaint)
    val len = words.length
    var totalWidth = 0f
    val widths = FloatArray(len)
    for (i in 0 until len) {
        val w = resolveCharWidth(words[i], textPaint)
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
    perfGetCharsTime += System.nanoTime() - start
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
    val start = System.nanoTime()
    ensureWidthCacheReady(textPaint)
    var x = 0f
    for (c in words) {
        x += resolveCharWidth(c, textPaint)
    }
    val char = TextChar(words, padding, x + padding)
    char.sentenceIndex = currentSentence
    for (ch in words) {
        if (ch == '。' || ch == '！' || ch == '？' || ch == '…') {
            currentSentence++
        }
    }
    perfGetCharsNormalTime += System.nanoTime() - start
    return listOf(char)
}

/** 检测是否包含代理对（emoji 等补充平面字符），有则不能逐字拆分 */
fun String.containsEmoji(): Boolean {
    for (ch in this) {
        if (Character.isSurrogate(ch)) return true
    }
    return false
}
