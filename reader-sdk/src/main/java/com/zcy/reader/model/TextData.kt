package com.zcy.reader.model

import android.graphics.RectF
import java.io.Serializable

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
    var bubbleRect: RectF? = null,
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
