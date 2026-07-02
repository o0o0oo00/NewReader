package com.zcy.reader.model

import java.io.Serializable

/**
 * 平台无关的矩形，替代 android.graphics.RectF
 */
data class FloatRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) : Serializable {
    fun width() = right - left
    fun height() = bottom - top
}

interface Line {
    val top: Int
    val bottom: Int
    val end: Float
}

data class TextLine(
    override val top: Int,
    override val bottom: Int,
    override val end: Float,
    val isParagraphLastLine: Boolean,
    val text: String,
    var chars: List<TextChar>,
    val baseLine: Float,
    val paragraphIndex: Int,
    var paragraphComment: ParagraphComment? = null,
    var bubbleRect: FloatRect? = null,
    val index: Int = 0,
) : Line {
    fun containsY(y: Int): Boolean {
        return y in top..bottom
    }

    fun lineHeight(): Int {
        return bottom - top
    }

    fun inRect(x: Int, y: Int): Boolean {
        return y in top..bottom && x in 0..end.toInt()
    }
}

data class TextChar(
    val char: String,
    val start: Float,
    val end: Float
) : Serializable {
    var tag: Any? = null
    var sentenceIndex: Int = 0
    var hasSentenceComment: Boolean = false

    fun contains(x: Float): Boolean {
        return x in (start..end)
    }
}
