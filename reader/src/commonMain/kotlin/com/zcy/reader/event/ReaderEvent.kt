package com.zcy.reader.event

import com.zcy.reader.model.Chapter
import com.zcy.reader.model.ParagraphComment
import com.zcy.reader.model.SelectionInfo

/** 阅读器向宿主回调的事件。 */
sealed interface ReaderEvent {
    data class SelectionChanged(val info: SelectionInfo?) : ReaderEvent
    data class SentenceCommentClick(
        val paragraphIndex: Int,
        val sentenceIndex: Int,
        val text: String,
    ) : ReaderEvent
    data class ParagraphCommentClick(val comment: ParagraphComment) : ReaderEvent
    data class ChapterChanged(val index: Int, val chapter: Chapter) : ReaderEvent
    data object EmptyAreaTap : ReaderEvent
}
