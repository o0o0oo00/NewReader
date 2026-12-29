package com.zcy.reader.cache

import com.zcy.reader.model.ChapterContent
import kotlinx.serialization.Serializable

/**
 * 章节正文缓存条目。
 * [updatedAt] 是写入缓存时该章的更新时间（毫秒）；为 null 表示书源没有提供更新时间，条目永不过期。
 */
@Serializable
data class CachedChapter(
    val content: ChapterContent,
    val updatedAt: Long? = null,
)

/**
 * 章节正文本地缓存契约，由宿主传给 ReaderScreen（为 null 时不缓存）。
 *
 * 阅读器加载章节时先查缓存：命中且未过期直接使用，不再调用 ChapterContentLoader；
 * 命中的缓存已过期时先展示旧内容，再后台调用 loader 刷新；
 * 只有没有缓存且 loader 也失败时才会进入加载失败状态。
 *
 * 过期规则：缓存条目与当前 Chapter.updatedAt 都有值且缓存值更旧才算过期；任一为 null 时永不过期。
 */
interface ChapterCache {

    suspend fun get(bookId: String, chapterId: String): CachedChapter?

    suspend fun put(bookId: String, chapterId: String, content: ChapterContent, updatedAt: Long? = null)

    /** 删除某本书的全部缓存章节（例如从书架移除时）。 */
    suspend fun clearBook(bookId: String)

    /** 清空全部缓存章节。 */
    suspend fun clearAll()
}

internal fun isCachedChapterStale(cached: CachedChapter, chapterUpdatedAt: Long?): Boolean {
    val cachedAt = cached.updatedAt ?: return false
    val current = chapterUpdatedAt ?: return false
    return cachedAt < current
}
