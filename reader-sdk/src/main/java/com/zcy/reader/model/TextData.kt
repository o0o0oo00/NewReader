package com.zcy.reader.model

import java.io.Serializable
import kotlin.random.Random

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
    var paragraphCommentCount: ParagraphCommentCount? = null,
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

    fun contains(x: Float): Boolean {
        return x in (start..end)
    }
}

data class ParagraphCommentCount(val count: Int, val meCount: Int) {
    companion object {
        fun newInstance(): ParagraphCommentCount {
            return ParagraphCommentCount(Random.nextInt(0, 999), Random.nextInt(0, 10))
        }
    }
}
