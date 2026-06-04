package com.zcy.reader.config

import com.zcy.reader.model.TextChar
import com.zcy.reader.model.TextLine

enum class ReadingMode {
    VERTICAL_SCROLL,
    HORIZONTAL_PAGE
}

/** 统一阅读器事件 */
sealed class ReaderEvent {
    data class SelectionChanged(val info: SelectionInfo?) : ReaderEvent()
    data class SentenceTap(val textChar: TextChar, val textLine: TextLine?) : ReaderEvent()
    data class BubbleTap(val paragraphComment: com.zcy.reader.model.ParagraphComment, val textLine: TextLine) : ReaderEvent()
    object EmptyAreaTap : ReaderEvent()
}

/** 选中信息 */
data class SelectionInfo(val paragraphIndex: Int = -1, val sentenceIndex: Int = -1)
