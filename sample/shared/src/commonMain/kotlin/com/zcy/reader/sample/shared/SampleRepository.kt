package com.zcy.reader.sample.shared

import com.zcy.reader.source.BookSource
import com.zcy.reader.source.LegadoSourceParser
import com.zcy.reader.source.SearchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** 书架上的在线书：记录书名与所属书源，打开时再按书源规则拉取目录与正文。 */
@Serializable
data class ShelfBook(
    val name: String,
    val author: String = "",
    val sourceUrl: String,
    val bookUrl: String,
    val coverUrl: String = "",
) {
    val key: String get() = "$sourceUrl|$bookUrl"
}

fun SearchResult.toShelfBook(): ShelfBook = ShelfBook(
    name = name,
    author = author,
    sourceUrl = sourceId,
    bookUrl = bookUrl,
    coverUrl = coverUrl,
)

/** 记录一次搜索：去重后移到最前，最多保留 8 条。 */
internal fun rememberSearchQuery(history: List<String>, query: String): List<String> {
    val q = query.trim()
    if (q.isEmpty()) return history
    return (listOf(q) + history.filterNot { it.equals(q, ignoreCase = true) }).take(8)
}

/** 书源与书架的本地持久化（示例用：两个 JSON 文件放在宿主的数据目录里）。 */
class SampleRepository(private val dir: String) {

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    suspend fun loadSources(): List<BookSource> = withContext(Dispatchers.Default) {
        readTextFile("$dir/sources.json")
            ?.let { runCatching { json.decodeFromString<List<BookSource>>(it) }.getOrNull() }
            .orEmpty()
    }

    suspend fun saveSources(list: List<BookSource>) = withContext(Dispatchers.Default) {
        writeTextFile("$dir/sources.json", json.encodeToString(list))
    }

    suspend fun loadShelf(): List<ShelfBook> = withContext(Dispatchers.Default) {
        readTextFile("$dir/shelf.json")
            ?.let { runCatching { json.decodeFromString<List<ShelfBook>>(it) }.getOrNull() }
            .orEmpty()
    }

    suspend fun saveShelf(list: List<ShelfBook>) = withContext(Dispatchers.Default) {
        writeTextFile("$dir/shelf.json", json.encodeToString(list))
    }

    suspend fun loadSearchHistory(): List<String> = withContext(Dispatchers.Default) {
        readTextFile("$dir/search_history.json")
            ?.let { runCatching { json.decodeFromString<List<String>>(it) }.getOrNull() }
            .orEmpty()
    }

    suspend fun saveSearchHistory(history: List<String>) = withContext(Dispatchers.Default) {
        writeTextFile("$dir/search_history.json", json.encodeToString(history))
    }

    /** 解析 Legado 书源 JSON 并合并进现有列表（同 url 覆盖），返回合并结果与新增/更新数量。 */
    fun importSources(existing: List<BookSource>, text: String): Pair<List<BookSource>, Int> {
        val incoming = LegadoSourceParser.parse(text)
        if (incoming.isEmpty()) return existing to 0
        val merged = existing.toMutableList()
        for (src in incoming) {
            val idx = merged.indexOfFirst { it.url == src.url }
            if (idx >= 0) merged[idx] = src else merged.add(src)
        }
        return merged to incoming.size
    }
}
