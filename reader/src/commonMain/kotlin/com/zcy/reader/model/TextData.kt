package com.zcy.reader.model

/** 平台无关的矩形，坐标为页面像素。 */
data class FloatRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    fun width(): Float = right - left
    fun height(): Float = bottom - top
}

/**
 * 排版后的最小字符单元。
 * 普通文本每字一个；包含 emoji 等代理对的行退化为整行一个单元，以避免拆散字形。
 */
data class TextChar(
    val char: String,
    val start: Float,
    val end: Float,
) {
    var sentenceIndex: Int = 0
    var hasSentenceComment: Boolean = false

    fun contains(x: Float): Boolean = x in start..end
}

/** 排版后的一行文本，坐标相对所在页面。 */
data class TextLine(
    val top: Int,
    val bottom: Int,
    val end: Float,
    val isParagraphLastLine: Boolean,
    val text: String,
    val chars: List<TextChar>,
    val baseLine: Float,
    val paragraphIndex: Int,
    val paragraphComment: ParagraphComment? = null,
    val bubbleRect: FloatRect? = null,
) {
    fun containsY(y: Int): Boolean = y in top..bottom

    fun lineHeight(): Int = bottom - top
}

/** 排版并分页后的一页。 */
data class PageInfo(
    val lines: List<TextLine>,
    val pageIndex: Int,
    val pageCount: Int,
    val startLineGlobalIndex: Int,
    val endLineGlobalIndex: Int,
)
