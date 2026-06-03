package com.zcy.reader.model

import java.io.Serializable

/** 段评信息 */
data class ParagraphComment(
    val paragraphIndex: Int = 0,
    val myCount: Int = 0,
    val totalCount: Int = 0,
    val authorCommented: Boolean = false,
)

/**
 * 章节信息（轻量，不含正文）
 */
data class Chapter(
    val id: String,
    val title: String,
    val index: Int = 0,
    val content: String = "",
    val paragraphCommentInfo: List<ParagraphComment> = emptyList(),
    // 句评：标记有评论的句子 sentenceIndex 集合（用于绘制波浪线）
    val commentedSentenceIndices: Set<Int> = emptySet(),
)

/**
 * 章节内容加载器（由 App 层实现）
 * SDK 按需回调，支持网络/本地文件/数据库等方式
 */
interface ChapterContentLoader {
    /** 加载指定章节的正文文本 */
    suspend fun load(chapterId: String): Chapter
}

data class BookBean(val id: String, val title: String, val content: String) : Serializable
