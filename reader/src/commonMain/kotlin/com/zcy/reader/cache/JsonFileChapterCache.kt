package com.zcy.reader.cache

import com.zcy.reader.model.ChapterContent
import com.zcy.reader.platform.deletePath
import com.zcy.reader.platform.readTextFile
import com.zcy.reader.platform.writeTextFile
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * 默认的跨平台文件章节缓存：每章一个 JSON 文件，存于 `<directory>/<书哈希>/<章哈希>.json`。
 * 目录名/文件名用 FNV-1a 64 位哈希，文件内保存原始 bookId/chapterId，哈希碰撞时当作未命中。
 * 不设容量上限，由宿主通过 [clearBook] / [clearAll] 手动清理。
 */
class JsonFileChapterCache(
    private val directory: String,
    private val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    },
) : ChapterCache {

    override suspend fun get(bookId: String, chapterId: String): CachedChapter? {
        val text = runCatching { readTextFile(entryPath(bookId, chapterId)) }.getOrNull() ?: return null
        val file = runCatching { json.decodeFromString(CacheFile.serializer(), text) }.getOrNull() ?: return null
        if (file.bookId != bookId || file.chapterId != chapterId) return null
        return CachedChapter(file.content, file.updatedAt)
    }

    override suspend fun put(bookId: String, chapterId: String, content: ChapterContent, updatedAt: Long?) {
        val file = CacheFile(bookId, chapterId, content, updatedAt)
        writeTextFile(entryPath(bookId, chapterId), json.encodeToString(CacheFile.serializer(), file))
    }

    override suspend fun clearBook(bookId: String) {
        runCatching { deletePath(bookDir(bookId)) }
    }

    override suspend fun clearAll() {
        runCatching { deletePath(directory) }
    }

    private fun bookDir(bookId: String): String = "$directory/${fnv64(bookId)}"

    private fun entryPath(bookId: String, chapterId: String): String =
        "${bookDir(bookId)}/${fnv64(chapterId)}.json"

    @Serializable
    private data class CacheFile(
        val bookId: String,
        val chapterId: String,
        val content: ChapterContent,
        val updatedAt: Long? = null,
    )

    private companion object {
        fun fnv64(value: String): String {
            var hash = -3750763034362895579L // 0xcbf29ce484222325
            for (b in value.encodeToByteArray()) {
                hash = hash xor (b.toLong() and 0xff)
                hash *= 1099511628211L // 0x100000001b3
            }
            return hash.toULong().toString(16).padStart(16, '0')
        }
    }
}
