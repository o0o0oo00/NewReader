package com.zcy.reader.model

import kotlinx.serialization.Serializable

/** 目录中的一章（轻量元数据，不含正文）。 */
data class Chapter(
    val id: String,
    val title: String,
    val index: Int = 0,
    /** 书源提供的章节更新时间（毫秒）；为 null 表示未知，对应缓存永不过期。 */
    val updatedAt: Long? = null,
)

/** 段评气泡数据。 */
@Serializable
data class ParagraphComment(
    val paragraphIndex: Int = 0,
    val myCount: Int = 0,
    val totalCount: Int = 0,
    val authorCommented: Boolean = false,
)

/**
 * 按需加载的一章正文及其可选批注。
 *
 * @param content 正文纯文本，按换行符分段
 * @param paragraphComments 段评数据，按 [ParagraphComment.paragraphIndex] 对应正文段落序号
 * @param commentedSentenceIndices 需要绘制句评波浪线的句子序号集合
 */
@Serializable
data class ChapterContent(
    val content: String,
    val paragraphComments: List<ParagraphComment> = emptyList(),
    val commentedSentenceIndices: Set<Int> = emptySet(),
)

/** 章节正文加载器，由宿主实现（数据库、文件、网络均可）。 */
fun interface ChapterContentLoader {
    suspend fun load(chapterId: String): ChapterContent
}

/** 长按选中的位置。 */
data class SelectionInfo(
    val paragraphIndex: Int = -1,
    val sentenceIndex: Int = -1,
)

/**
 * 书签：按“章 + 段落”锚定，字号/行距变化重新分页后仍能定位到对应内容。
 * [excerpt] 为添加时所在页的文本摘要，仅用于列表展示。
 */
@Serializable
data class ReaderBookmark(
    val chapterIndex: Int,
    val chapterTitle: String,
    val paragraphIndex: Int,
    val excerpt: String = "",
)
