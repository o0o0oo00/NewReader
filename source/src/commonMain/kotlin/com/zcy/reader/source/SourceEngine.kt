package com.zcy.reader.source

import com.fleeksoft.ksoup.Ksoup
import com.fleeksoft.ksoup.nodes.Element
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 简版书源引擎：搜索 / 目录 / 正文三件事，全部复用 [RuleEngine] 的 Legado 规则子集。
 * 不做 JS 规则、发现页、翻页合并（nextTocUrl / nextContentUrl）与漫画。
 */
class SourceEngine(private val http: HttpFetcher = defaultHttpFetcher()) {

    suspend fun search(source: BookSource, key: String): List<SearchResult> {
        val searchUrl = source.searchUrl.trim()
        if (searchUrl.isEmpty()) return emptyList()
        // JS 生成的搜索地址无法静态求值，直接跳过，避免发出无效请求
        if (searchUrl.startsWith("@js:", true) || searchUrl.startsWith("<js>", true)) return emptyList()
        val (tpl, opt) = splitUrlOptions(searchUrl)
        var url = fillTemplate(tpl, key).trim()
        if (url.isEmpty()) return emptyList()
        if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) {
            url = resolveUrl(source.url, url)
        }
        val hasPlaceholder = PLACEHOLDER.containsMatchIn(tpl)
        if (!hasPlaceholder && !KEY_PARAM.containsMatchIn(tpl)) {
            url += (if (url.contains('?')) "&" else "?") + "key=" + encodeQuery(key)
        }
        val method = opt?.str("method").orEmpty().uppercase().ifEmpty { "GET" }
        val headers = headersFor(source) + (opt?.obj("headers")?.let(::stringMap) ?: emptyMap())
        val body = if (method == "POST") fillTemplate(opt?.str("body").orEmpty(), key) else null
        val page = http.fetch(
            HttpRequest(
                url,
                method,
                headers,
                body,
                charset = opt?.str("charset")?.takeIf { it.isNotBlank() }
                    ?: source.charset.takeIf { it.isNotBlank() },
            )
        )
        val json = parseJson(page.body)
        val doc = if (json == null) runCatching { Ksoup.parse(page.body, page.url) }.getOrNull() else null

        val listRule = source.ruleSearch.bookList.trim()
        val items: List<Pair<Element?, JsonElement?>> = when {
            listRule.isBlank() -> emptyList()
            json != null && isJsonRule(listRule) -> jsonList(json, listRule).map { null to it }
            doc != null -> RuleEngine.selectNodes(doc, listRule).map { it to null }
            else -> emptyList()
        }
        val out = ArrayList<SearchResult>()
        val seen = HashSet<String>()
        for ((node, itemJson) in items.take(40)) {
            val ctx = RuleContext(root = node, baseUrl = page.url, json = itemJson)
            val name = RuleEngine.evalFirst(source.ruleSearch.name, ctx)
                .ifBlank { RuleEngine.evalFirst("h3 a@text", ctx) }
                .ifBlank { RuleEngine.evalFirst("h2 a@text", ctx) }
                .ifBlank { RuleEngine.evalFirst("h4 a@text", ctx) }
            if (name.isEmpty() || name.length > 60) continue
            val rawUrl = RuleEngine.evalFirst(source.ruleSearch.bookUrl, ctx)
                .ifBlank { RuleEngine.evalFirst("a@href", ctx) }
                .ifBlank {
                    if (node != null && node.tagName() == "a") node.attr("href") else ""
                }
            if (rawUrl.isBlank()) continue
            val absUrl = resolveUrl(page.url, rawUrl)
            if (absUrl.isBlank() || absUrl == page.url) continue
            if (!seen.add(absUrl)) continue
            val cover = RuleEngine.evalFirst(source.ruleSearch.coverUrl, ctx)
            out += SearchResult(
                name = name.trim(),
                author = RuleEngine.evalFirst(source.ruleSearch.author, ctx).ifBlank { "佚名" },
                bookUrl = absUrl,
                sourceId = source.id,
                sourceName = source.name,
                intro = RuleEngine.evalFirst(source.ruleSearch.intro, ctx).take(120),
                coverUrl = if (cover.isBlank()) "" else resolveUrl(page.url, cover),
                kind = RuleEngine.evalFirst(source.ruleSearch.kind, ctx),
                lastChapter = RuleEngine.evalFirst(source.ruleSearch.lastChapter, ctx),
            )
        }
        return out
    }

    suspend fun toc(source: BookSource, bookUrl: String): List<SourceChapter> {
        val page = fetchPage(source, bookUrl)
        val pageJson = parseJson(page.body)
        val tocUrlRule = source.ruleBookInfo.tocUrl.trim()
        var tocUrl: String? = null
        var tocJson: JsonElement? = null
        var tocDoc: Element? = null
        var tocPageUrl = page.url

        if (pageJson != null) {
            if (tocUrlRule.isNotEmpty()) {
                val t = RuleEngine.evalFirst(tocUrlRule, RuleContext(baseUrl = page.url, json = bookInfoRoot(source, pageJson)))
                if (t.isNotBlank()) tocUrl = resolveUrl(page.url, t)
            }
            if (tocUrl == null || tocUrl == page.url) tocJson = pageJson
        } else {
            val doc = Ksoup.parse(page.body, page.url)
            if (tocUrlRule.isNotEmpty()) {
                val t = RuleEngine.evalFirst(tocUrlRule, RuleContext(doc, page.url))
                if (t.isNotBlank()) tocUrl = resolveUrl(page.url, t)
            }
            if (tocUrl == null) tocDoc = doc
        }
        if (tocUrl != null) {
            val tp = fetchPage(source, tocUrl)
            tocPageUrl = tp.url
            tocJson = parseJson(tp.body)
            tocDoc = if (tocJson == null) Ksoup.parse(tp.body, tp.url) else null
        }
        if (tocJson != null && source.ruleToc.chapterList.trim().isBlank()) return emptyList()

        val out = ArrayList<SourceChapter>()
        val seen = HashSet<String>()
        val seenPages = HashSet<String>()
        seenPages.add(tocPageUrl)
        var curJson = tocJson
        var curDoc = tocDoc
        var curUrl = tocPageUrl
        var pageCount = 0
        while (pageCount < MAX_TOC_PAGES) {
            pageCount++
            val before = out.size
            when {
                curJson != null -> appendJsonToc(source, curJson, curUrl, out, seen)
                curDoc != null -> appendHtmlToc(source, curDoc, curUrl, out, seen)
                else -> break
            }
            // HTML 目录首页可能只放了“下一页”链接而没有章节；后续页拿不到新章节就停止
            if (pageCount > 1 && out.size == before) break
            val nextRule = source.ruleToc.nextTocUrl.trim()
            if (nextRule.isEmpty()) break
            val ctx = if (curJson != null) {
                RuleContext(baseUrl = curUrl, json = curJson)
            } else {
                curDoc?.let { RuleContext(it, curUrl) } ?: break
            }
            val nextRaw = RuleEngine.evalFirst(nextRule, ctx)
            val nextUrl = if (nextRaw.isBlank()) "" else resolveUrl(curUrl, nextRaw)
            if (nextUrl.isBlank() || !seenPages.add(nextUrl)) break
            val np = fetchPage(source, nextUrl)
            curUrl = np.url
            curJson = parseJson(np.body)
            curDoc = if (curJson == null) Ksoup.parse(np.body, np.url) else null
        }
        return out
    }

    private fun appendJsonToc(
        source: BookSource,
        json: JsonElement,
        baseUrl: String,
        out: MutableList<SourceChapter>,
        seen: MutableSet<String>,
    ) {
        val items = jsonList(json, source.ruleToc.chapterList.trim())
        for (item in items.take(5000)) {
            val ctx = RuleContext(baseUrl = baseUrl, json = item)
            val title = RuleEngine.evalFirst(source.ruleToc.chapterName, ctx)
                .replace(Regex("\\s+"), " ").trim().take(80)
            val href = RuleEngine.evalFirst(source.ruleToc.chapterUrl, ctx)
            if (title.isEmpty() || href.isBlank()) continue
            val url = resolveUrl(baseUrl, href)
            if (url.isBlank() || !seen.add(url)) continue
            val updatedAt = parseTimestamp(RuleEngine.evalFirst(source.ruleToc.updateTime, ctx))
            out += SourceChapter(title, url, updatedAt)
        }
    }

    private fun appendHtmlToc(
        source: BookSource,
        doc: Element,
        baseUrl: String,
        out: MutableList<SourceChapter>,
        seen: MutableSet<String>,
    ) {
        var nodes: List<Element> = RuleEngine.selectNodes(doc, source.ruleToc.chapterList)
        if (nodes.isEmpty()) {
            for (sel in FALLBACK_TOC) {
                val found = runCatching { doc.select(sel).toList() }.getOrDefault(emptyList())
                if (found.isNotEmpty()) {
                    nodes = found
                    break
                }
            }
        }
        for (node in nodes.take(5000)) {
            val ctx = RuleContext(node, baseUrl)
            val title = RuleEngine.evalFirst(source.ruleToc.chapterName, ctx)
                .ifBlank { node.text() }
                .replace(Regex("\\s+"), " ").trim().take(80)
            val href = RuleEngine.evalFirst(source.ruleToc.chapterUrl, ctx)
            if (title.isEmpty() || href.isBlank()) continue
            val url = resolveUrl(baseUrl, href)
            if (url.isBlank() || !seen.add(url)) continue
            val updatedAt = parseTimestamp(RuleEngine.evalFirst(source.ruleToc.updateTime, ctx))
            out += SourceChapter(title, url, updatedAt)
        }
    }

    suspend fun content(source: BookSource, chapterUrl: String): String {
        val paras = ArrayList<String>()
        val seen = HashSet<String>()
        var url: String? = chapterUrl
        var pages = 0
        while (pages < MAX_CONTENT_PAGES) {
            val current = url ?: break
            if (!seen.add(current)) break
            pages++
            val page = fetchPage(source, current)
            val json = parseJson(page.body)
            val doc = if (json == null) Ksoup.parse(page.body, page.url) else null
            val ctx = if (json != null) {
                RuleContext(baseUrl = page.url, json = json)
            } else {
                RuleContext(doc!!, page.url)
            }
            val raw = RuleEngine.evalList(source.ruleContent.content, ctx)
                .firstOrNull { it.isNotBlank() }
                .orEmpty()
            var pageParas = toParagraphs(raw, page.url)
            if (json == null && doc != null && pageParas.sumOf { it.length } < 60) {
                var best = pageParas
                for (sel in FALLBACK_CONTENT) {
                    val el = runCatching { doc.select(sel).firstOrNull() }.getOrNull() ?: continue
                    val cand = htmlToParagraphs(el.html(), page.url)
                    if (cand.sumOf { it.length } > best.sumOf { it.length }) best = cand
                }
                if (best.isNotEmpty()) pageParas = best
            }
            paras += pageParas
            val nextRule = source.ruleContent.nextContentUrl.trim()
            url = if (nextRule.isEmpty()) null else {
                val next = RuleEngine.evalFirst(nextRule, ctx)
                val resolved = if (next.isBlank()) "" else resolveUrl(page.url, next)
                resolved.takeIf { it.isNotBlank() && it != page.url && it != current }
            }
        }
        return paras.joinToString("\n")
    }

    private suspend fun fetchPage(source: BookSource, url: String): HttpResponse {
        val headers = headersFor(source) + ("Referer" to source.url)
        return http.fetch(
            HttpRequest(url, headers = headers, charset = source.charset.takeIf { it.isNotBlank() })
        )
    }

    private fun toParagraphs(raw: String, baseUrl: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return if (raw.contains('<')) {
            htmlToParagraphs(raw, baseUrl)
        } else {
            raw.split('\n').map { it.replace('\u00a0', ' ').trim() }.filter { it.isNotEmpty() }
        }
    }

    private fun headersFor(source: BookSource): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        out["User-Agent"] =
            "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36"
        if (source.header.isNotBlank()) {
            runCatching { lenientJson.parseToJsonElement(source.header) as? JsonObject }.getOrNull()?.let { obj ->
                obj.forEach { (k, v) -> (v as? JsonPrimitive)?.let { out[k] = it.content } }
            }
        }
        return out
    }

    private fun splitUrlOptions(raw: String): Pair<String, JsonObject?> {
        val idx = raw.lastIndexOf(",{")
        if (idx > 0) {
            val sub = raw.substring(idx + 1)
            // 真实书源里选项常用单引号（如 {'method':'POST'}），解析失败时替换后再试一次
            val opt = runCatching { lenientJson.parseToJsonElement(sub) as? JsonObject }.getOrNull()
                ?: runCatching { lenientJson.parseToJsonElement(sub.replace('\'', '"')) as? JsonObject }.getOrNull()
            if (opt != null) return raw.substring(0, idx) to opt
        }
        return raw to null
    }

    private fun fillTemplate(tpl: String, key: String): String =
        tpl.replace(PLACEHOLDER, encodeQuery(key)).replace(PAGE_PLACEHOLDER, "1")

    private fun parseJson(body: String): JsonElement? {
        val t = body.trim()
        if (t.isEmpty() || (t[0] != '{' && t[0] != '[')) return null
        return runCatching { lenientJson.parseToJsonElement(t) }.getOrNull()
    }

    /** 章节更新时间：Unix 秒（10 位）转毫秒，毫秒（≥12 位）原样；非数字或过小视为未知。 */
    private fun parseTimestamp(raw: String): Long? {
        val n = raw.trim().toLongOrNull() ?: return null
        return when {
            n in 1_000_000_000L..99_999_999_999L -> n * 1000
            n >= 100_000_000_000L -> n
            else -> null
        }
    }

    /** bookInfo.init 规则（如 `$.data`）指定书籍详情 JSON 的根节点，默认整个响应体。 */
    private fun bookInfoRoot(source: BookSource, json: JsonElement): JsonElement {
        val init = source.ruleBookInfo.init.trim()
        if (init.isEmpty() || !isJsonRule(init)) return json
        return JsonPath.query(json, stripJsonPrefix(init)).firstOrNull() ?: json
    }

    private fun stringMap(obj: JsonObject): Map<String, String> =
        obj.mapNotNull { (k, v) -> (v as? JsonPrimitive)?.let { k to it.content } }.toMap()

    private fun isJsonRule(rule: String): Boolean =
        rule.startsWith("$") || rule.startsWith("@json:", ignoreCase = true)

    /** JSON 列表规则：末尾取到的数组直接展开成列表项（`$.data` → data 数组的每个元素）。 */
    private fun jsonList(root: JsonElement, rule: String): List<JsonElement> {
        if (!isJsonRule(rule)) return emptyList()
        return JsonPath.query(root, stripJsonPrefix(rule)).flatMap { el ->
            if (el is JsonArray) el.toList() else listOf(el)
        }
    }

    private fun stripJsonPrefix(rule: String): String =
        rule.replace(Regex("^@json:", RegexOption.IGNORE_CASE), "")

    private fun JsonObject.str(key: String): String = (this[key] as? JsonPrimitive)?.content.orEmpty()
    private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

    private companion object {
        const val MAX_TOC_PAGES = 50
        const val MAX_CONTENT_PAGES = 30
        val lenientJson = Json { ignoreUnknownKeys = true; isLenient = true }
        // Android ICU 不允许未转义的右花括号，这里全部转义
        val PLACEHOLDER = Regex("\\{\\{\\s*key\\s*\\}\\}|\\{key\\}|%s", RegexOption.IGNORE_CASE)
        val PAGE_PLACEHOLDER = Regex("\\{\\{\\s*page\\s*\\}\\}|\\{page\\}", RegexOption.IGNORE_CASE)
        val KEY_PARAM = Regex("[?&](key|q|wd|kw|word|query|searchkey|keyword)=", RegexOption.IGNORE_CASE)
        val FALLBACK_TOC = listOf(
            "#list dd a", "#list li a", ".listmain dd a", ".listmain li a",
            "#chapterlist a", "#chapterlist li a", "#chapterlist dd a",
            ".chapter-list a", ".chapterlist a", "ul.chapter li a",
            ".section-list li a", "#chapters a", "dl dd a",
        )
        val FALLBACK_CONTENT = listOf(
            "#content", "#chaptercontent", "#booktxt", "#htmlContent", "#nr1",
            "#chapterContent", ".content", ".read-content", "#article", "article",
        )
    }
}
