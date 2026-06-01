package com.zcy.reader.model

import java.io.Serializable

/**
 * 章节元数据（轻量，不含正文）
 */
data class ChapterMeta(
    val id: String,
    val title: String,
    val index: Int,
)

/**
 * 章节内容加载器（由 App 层实现）
 * SDK 按需回调，支持网络/本地文件/数据库等方式
 */
interface ChapterContentLoader {
    /** 加载指定章节的正文文本 */
    suspend fun load(chapterId: String): String
}

// ── 兼容旧版 ──

data class BookChapter(val cid: String, val title: String, val content: String) : Serializable
data class BookBean(val id: String, val title: String, val content: String) : Serializable

fun BookChapter.toMeta(): ChapterMeta = ChapterMeta(
    id = cid,
    title = title,
    index = 0,
)
