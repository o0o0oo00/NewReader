package com.zcy.reader.source

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/**
 * 简版 Legado(开源阅读) 兼容书源。字段名与 Legado 导出的书源 JSON 一致，
 * 只保留搜索 / 目录 / 正文三组规则；JS 规则（@js:、{{}}）与发现页暂不支持。
 */
@Serializable
data class BookSource(
    val name: String,
    val url: String,
    val group: String = "",
    val enabled: Boolean = true,
    val charset: String = "",
    val header: String = "",
    val searchUrl: String = "",
    val ruleSearch: SearchRule = SearchRule(),
    val ruleBookInfo: BookInfoRule = BookInfoRule(),
    val ruleToc: TocRule = TocRule(),
    val ruleContent: ContentRule = ContentRule(),
) {
    val id: String get() = url
}

@Serializable
data class SearchRule(
    val bookList: String = "",
    val name: String = "",
    val author: String = "",
    val bookUrl: String = "",
    val intro: String = "",
    val coverUrl: String = "",
    val kind: String = "",
    val lastChapter: String = "",
)

@Serializable
data class BookInfoRule(
    val init: String = "",
    val name: String = "",
    val author: String = "",
    val intro: String = "",
    val coverUrl: String = "",
    val tocUrl: String = "",
)

@Serializable
data class TocRule(
    val chapterList: String = "",
    val chapterName: String = "",
    val chapterUrl: String = "",
    val nextTocUrl: String = "",
    /** 章节更新时间规则（值需为 Unix 秒或毫秒时间戳；非数字视为未知）。 */
    val updateTime: String = "",
)

@Serializable
data class ContentRule(
    val content: String = "",
    val nextContentUrl: String = "",
)

/** 搜索结果（附带所属书源信息，方便宿主展示与加书架）。 */
data class SearchResult(
    val name: String,
    val author: String,
    val bookUrl: String,
    val sourceId: String,
    val sourceName: String,
    val intro: String = "",
    val coverUrl: String = "",
    val kind: String = "",
    val lastChapter: String = "",
)

data class SourceChapter(val title: String, val url: String, val updatedAt: Long? = null)

/** 把 Legado 导出的书源 JSON 解析为 [BookSource] 列表：支持数组、常见包裹字段或单个书源对象。 */
object LegadoSourceParser {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parse(text: String): List<BookSource> {
        val root = runCatching { json.parseToJsonElement(text.trim()) }.getOrNull() ?: return emptyList()
        return parseElement(root)
    }

    fun parseElement(root: JsonElement): List<BookSource> {
        val array: List<JsonElement> = when (root) {
            is JsonArray -> root
            is JsonObject -> {
                val wrapped = listOf("bookSource", "bookSources", "sources", "data")
                    .firstNotNullOfOrNull { key -> (root[key] as? JsonArray) }
                wrapped ?: if (root.hasSourceName()) listOf(root) else emptyList()
            }
            else -> emptyList()
        }
        return array.mapNotNull { (it as? JsonObject)?.let(::toSource) }
    }

    private fun JsonObject.hasSourceName(): Boolean =
        str("bookSourceName").isNotBlank() || str("name").isNotBlank()

    private fun toSource(o: JsonObject): BookSource? {
        val name = o.str("bookSourceName").ifBlank { o.str("name") }
        val url = o.str("bookSourceUrl").ifBlank { o.str("url") }.trimEnd('/')
        if (name.isBlank() || url.isBlank()) return null
        val rs = o.obj("ruleSearch")
        val rbi = o.obj("ruleBookInfo")
        val rt = o.obj("ruleToc")
        val rc = o.obj("ruleContent")
        return BookSource(
            name = name,
            url = url,
            group = o.str("bookSourceGroup"),
            enabled = (o["enabled"] as? JsonPrimitive)?.booleanOrNull ?: true,
            charset = o.str("charset"),
            header = o.str("header"),
            searchUrl = o.str("searchUrl"),
            ruleSearch = SearchRule(
                bookList = rs.str("bookList"),
                name = rs.str("name"),
                author = rs.str("author"),
                bookUrl = rs.str("bookUrl"),
                intro = rs.str("intro"),
                coverUrl = rs.str("coverUrl"),
                kind = rs.str("kind"),
                lastChapter = rs.str("lastChapter"),
            ),
            ruleBookInfo = BookInfoRule(
                init = rbi.str("init"),
                name = rbi.str("name"),
                author = rbi.str("author"),
                intro = rbi.str("intro"),
                coverUrl = rbi.str("coverUrl"),
                tocUrl = rbi.str("tocUrl"),
            ),
            ruleToc = TocRule(
                chapterList = rt.str("chapterList"),
                chapterName = rt.str("chapterName"),
                chapterUrl = rt.str("chapterUrl"),
                nextTocUrl = rt.str("nextTocUrl"),
                updateTime = rt.str("updateTime"),
            ),
            ruleContent = ContentRule(
                content = rc.str("content"),
                nextContentUrl = rc.str("nextContentUrl"),
            ),
        )
    }

    private fun JsonObject.obj(key: String): JsonObject = this[key] as? JsonObject ?: JsonObject(emptyMap())

    private fun JsonObject.str(key: String): String {
        val v = this[key] as? JsonPrimitive ?: return ""
        return if (v.isString) v.content else v.content
    }
}
