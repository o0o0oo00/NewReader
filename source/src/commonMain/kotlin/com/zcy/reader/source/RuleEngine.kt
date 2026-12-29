package com.zcy.reader.source

import com.fleeksoft.ksoup.Ksoup
import com.fleeksoft.ksoup.nodes.Element
import com.fleeksoft.ksoup.nodes.TextNode
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 书源规则引擎（Legado 规则子集）：
 * - CSS 选择器 + `@text/@href/@src/@html/@owntext/@textNodes`
 * - Legado 旧语法 `class.x@tag.a@text`，支持 `.0` 取位与 `!0` / `!-1` 剔除
 * - `text.可见文字@href` 文字匹配
 * - `||` 备选、`&&` 合并、`##正则##替换` 后处理（`###` 仅取匹配）
 * - JSON 规则 `$..路径`、`@json:`（支持 `..` 递归与 `[*]` 通配）与 JSON 字段直读
 * - `{{$.字段}}` JSON 模板（如 `bookUrl: /novels/api/book/{{$.book_id}}`）
 * JS 规则（`@js:`、`<js>`）不支持：纯 JS 规则返回空，`前缀@js:...` 保留 JS 之前的前缀。
 */
internal data class RuleContext(
    val root: Element? = null,
    val baseUrl: String = "",
    val json: JsonElement? = null,
)

internal object RuleEngine {

    private val ATTRS = setOf("text", "owntext", "href", "src", "html", "content", "textnodes")
    private val TEXT_MATCH_TAGS = "a,button,option,li,span,div,p,td,dd,dt,em,strong,label"
    private val JSON_TPL = Regex("\\{\\{\\s*(\\$[^{}]*?)\\s*\\}\\}")

    fun evalList(rule: String?, ctx: RuleContext): List<String> {
        var raw = rule?.trim().orEmpty()
        if (raw.isEmpty()) return emptyList()
        val templated = raw.contains("{{") && ctx.json != null
        if (templated) {
            raw = JSON_TPL.replace(raw) { m ->
                val el = JsonPath.query(ctx.json, m.groupValues[1]).firstOrNull()
                when (el) {
                    null, is JsonNull -> ""
                    is JsonPrimitive -> el.content
                    else -> el.toString()
                }
            }.trim()
            if (raw.isEmpty()) return emptyList()
        }
        // JS 规则不支持：纯 JS 返回空，前缀规则只保留 @js: 之前的部分
        if (raw.startsWith("<js>", true) || raw.startsWith("@js:", true)) return emptyList()
        raw.indexOf("@js:", ignoreCase = true).takeIf { it >= 0 }?.let { raw = raw.substring(0, it).trim() }
        if (raw.isEmpty()) return emptyList()
        if (templated && raw.none { it in "@#$" }) return listOf(raw)

        // JSON 源字段直读（如 name / author）
        val jsonObj = ctx.json as? JsonObject
        if (jsonObj != null && isPlainJsonKey(raw)) {
            val direct = jsonField(jsonObj, raw)
            if (direct != null) return listOf(jsonScalar(direct))
        }

        // 后处理 ##正则##替换 / ###只取匹配
        val (core, post) = splitPost(raw)
        if (post != null) {
            val base = evalList(core, ctx).map { applyPost(it, post) }
            return if (post.matchOnly) base.filter { it.isNotEmpty() } else base
        }

        // 备选规则
        if (raw.contains("||")) {
            for (alt in raw.split("||")) {
                val r = evalList(alt.trim(), ctx)
                if (r.isNotEmpty() && r[0].isNotBlank()) return r
            }
            return emptyList()
        }

        // 并列规则
        if (raw.contains("&&")) {
            val out = ArrayList<String>()
            for (part in raw.split("&&")) out += evalList(part.trim(), ctx)
            return out
        }

        // JSON 路径
        if (raw.startsWith("$") || raw.startsWith("@json:", ignoreCase = true)) {
            val path = raw.replace(Regex("^@json:", RegexOption.IGNORE_CASE), "")
            val json = ctx.json ?: return emptyList()
            return JsonPath.query(json, path).filter { it !is kotlinx.serialization.json.JsonNull }.map { el ->
                if (el is JsonPrimitive) el.content else el.toString()
            }
        }

        // 纯属性规则（如 chapterName = "text"，chapterUrl = "href"）
        val lower = raw.lowercase()
        if (lower in ATTRS && ctx.root != null) {
            return listOf(extract(ctx.root, lower, ctx.baseUrl)).filter { it.isNotEmpty() }
        }

        val spec = splitRule(raw) ?: return emptyList()
        val nodes = selectNodes(ctx.root, raw)
        if (nodes.isEmpty()) return emptyList()
        return nodes.map { extract(it, spec.attr ?: "text", ctx.baseUrl) }.filter { it.isNotEmpty() }
    }

    fun evalFirst(rule: String?, ctx: RuleContext): String =
        evalList(rule, ctx).firstOrNull { it.isNotBlank() }?.trim().orEmpty()

    /** 选择节点：支持 text. 文字匹配、旧语法步进与纯 CSS。 */
    fun selectNodes(root: Element?, rule: String): List<Element> {
        if (root == null) return emptyList()
        val spec = splitRule(rule) ?: return emptyList()
        if (spec.text != null) return textNodes(root, spec.text)
        return if (spec.steps != null) selectSteps(root, spec.steps) else runCatching { root.select(spec.sel).toList() }.getOrDefault(emptyList())
    }

    private fun jsonScalar(el: JsonElement): String = when (el) {
        is JsonPrimitive -> el.content
        else -> el.toString()
    }

    private fun isPlainJsonKey(key: String): Boolean =
        key.isNotEmpty() && key.none { it in "#@>: \t\n[]" }

    private fun jsonField(obj: JsonObject, key: String): JsonElement? {
        if (obj.containsKey(key)) return obj[key]
        if (!key.contains('.')) return null
        var cur: JsonElement = obj
        for (part in key.split('.')) {
            cur = (cur as? JsonObject)?.get(part) ?: return null
        }
        return cur
    }

    // ---------- 规则语法拆分 ----------

    private data class Step(
        val css: String,
        val index: Int? = null,
        val skip: IntRange? = null,
    )

    private data class RuleSpec(
        val sel: String = "",
        val attr: String? = null,
        val steps: List<Step>? = null,
        val text: String? = null,
    )

    private data class Post(val regex: String, val repl: String?, val matchOnly: Boolean)

    private fun splitPost(rule: String): Pair<String, Post?> {
        val i = rule.indexOf("##")
        if (i < 0) return rule.trim() to null
        val core = rule.substring(0, i).trim()
        var rest = rule.substring(i)
        val matchOnly = rest.startsWith("###")
        rest = if (matchOnly) rest.substring(3) else rest.substring(2)
        val j = rest.indexOf("##")
        val (regex, repl) = if (j >= 0) rest.substring(0, j) to rest.substring(j + 2) else rest to null
        return core to Post(regex, repl, matchOnly)
    }

    private fun applyPost(value: String, post: Post): String {
        if (post.regex.isEmpty()) return value
        return runCatching {
            val regex = Regex(post.regex)
            if (post.matchOnly) {
                regex.find(value)?.value?.trim().orEmpty()
            } else {
                val replaced = if (post.repl == null) regex.replace(value, "") else regex.replace(value, post.repl)
                replaced.trim()
            }
        }.getOrDefault(value)
    }

    private fun splitRule(rule: String): RuleSpec? {
        val raw = rule.trim()
        if (raw.isEmpty()) return null
        if (raw.startsWith("text.", ignoreCase = true)) {
            var rest = raw.substring(5)
            var attr: String? = null
            Regex("@(text|href|src|html|content|owntext)$", RegexOption.IGNORE_CASE).find(rest)?.let { m ->
                attr = m.groupValues[1].lowercase()
                rest = rest.substring(0, m.range.first)
            }
            return RuleSpec(text = rest.trim(), attr = attr)
        }
        val parts = raw.split('@').map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
        if (parts.isEmpty()) return null
        var attr: String? = null
        if (parts.size > 1 && parts.last().lowercase() in ATTRS) {
            attr = parts.removeAt(parts.lastIndex).lowercase()
        }
        val sel = parts.joinToString("@").trim()
        if (sel.isEmpty()) return null
        val legacy = raw.contains('@') || sel.startsWith("class.") || sel.startsWith("id.") || sel.startsWith("tag.")
        return RuleSpec(sel = sel, attr = attr, steps = if (legacy) parseSteps(sel) else null)
    }

    private fun parseSteps(sel: String): List<Step> {
        val steps = ArrayList<Step>()
        for (rawPart in sel.split('@')) {
            var p = rawPart.trim()
            if (p.isEmpty()) continue
            var skip: IntRange? = null
            Regex("^(.*?)!(-?\\d+)(?::(-?\\d+))?$").find(p)?.let { m ->
                if (m.groupValues[1].isNotEmpty()) {
                    val a = m.groupValues[2].toInt()
                    val b = if (m.groupValues[3].isNotEmpty()) m.groupValues[3].toInt() else a
                    skip = minOf(a, b)..maxOf(a, b)
                    p = m.groupValues[1].trim()
                }
            }
            Regex("^(class|id|tag)\\.(.+)$").find(p)?.let { m ->
                var name = m.groupValues[2]
                var index: Int? = null
                Regex("^(.+)\\.(-?\\d+)$").find(name)?.let { im ->
                    name = im.groupValues[1]
                    index = im.groupValues[2].toInt()
                }
                val css = when (m.groupValues[1]) {
                    "class" -> ".$name"
                    "id" -> "#$name"
                    else -> name
                }
                steps += Step(css, index, skip)
                continue
            }
            Regex("^([A-Za-z][\\w-]*)(?:\\.(-?\\d+))?$").find(p)?.let { m ->
                val index = m.groupValues[2].takeIf { it.isNotEmpty() }?.toInt()
                steps += Step(m.groupValues[1], index, skip)
                continue
            }
            steps += Step(p, skip = skip)
        }
        return steps
    }

    private fun selectSteps(root: Element, steps: List<Step>): List<Element> {
        var pool = listOf(root)
        for (st in steps) {
            val next = ArrayList<Element>()
            for (r in pool) {
                val found = runCatching { r.select(st.css).toList() }.getOrDefault(emptyList())
                next.addAll(found)
            }
            var list: List<Element> = next
            st.skip?.let { range ->
                list = list.filterIndexed { idx, _ ->
                    val s = if (range.first < 0) list.size + range.first else range.first
                    val e = if (range.last < 0) list.size + range.last else range.last
                    idx !in minOf(s, e)..maxOf(s, e)
                }
            }
            if (list.isEmpty()) return emptyList()
            val index = st.index
            if (index == null) {
                pool = list
            } else {
                val i = if (index < 0) list.size + index else index
                val picked = list.getOrNull(i) ?: return emptyList()
                pool = listOf(picked)
            }
        }
        return pool
    }

    private fun textNodes(root: Element, want: String): List<Element> {
        val target = want.replace(Regex("\\s+"), "").trim()
        if (target.isEmpty()) return emptyList()
        val exact = ArrayList<Element>()
        val starts = ArrayList<Element>()
        val has = ArrayList<Element>()
        for (el in root.select(TEXT_MATCH_TAGS)) {
            val t = el.text().replace(Regex("\\s+"), "").trim()
            if (t.isEmpty() || t.length > 40) continue
            when {
                t == target -> exact.add(el)
                t.startsWith(target) -> starts.add(el)
                t.contains(target) -> has.add(el)
            }
        }
        return exact + starts + has
    }

    private fun extract(node: Element?, attr: String, baseUrl: String): String {
        if (node == null) return ""
        return when (attr) {
            "html", "content" -> node.html()
            "textnodes" -> node.textNodes().map { it.text().trim() }.filter { it.isNotEmpty() }.joinToString(" ")
            "owntext" -> node.ownText().replace('\u00a0', ' ').trim()
            "href", "src" -> {
                var v = node.attr(attr)
                if (v.isBlank()) {
                    val inner = node.select(if (attr == "href") "a[href]" else "img[src]").firstOrNull()
                    if (inner != null) v = inner.attr(attr)
                }
                if (v.isBlank()) {
                    val up = node.parents().firstOrNull { it.tagName() == (if (attr == "href") "a" else "img") }
                    if (up != null) v = up.attr(attr)
                }
                if (v.isBlank()) "" else resolveUrl(baseUrl, v.trim())
            }
            else -> node.text().replace('\u00a0', ' ').trim()
        }
    }
}

/** 极简 JSONPath：`$.a.b[0]`、`$.list[*].name`、`$..key`、`@json:` 前缀由调用方去掉。 */
internal object JsonPath {
    private sealed interface Tok {
        data class Key(val key: String) : Tok
        data class Index(val index: Int) : Tok
        data object Wildcard : Tok
        data class Desc(val key: String) : Tok
    }

    fun query(root: JsonElement, path: String): List<JsonElement> {
        val s = path.trim().removePrefix("$")
        val toks = tokenize(s) ?: return emptyList()
        var cur = listOf(root)
        for (tok in toks) {
            val next = ArrayList<JsonElement>()
            for (v in cur) {
                when (tok) {
                    is Tok.Key -> when (v) {
                        is JsonObject -> v[tok.key]?.let { next += it }
                        is JsonArray -> tok.key.toIntOrNull()?.let { i -> v.getOrNull(i)?.let { next += it } }
                        else -> {}
                    }
                    is Tok.Index -> (v as? JsonArray)?.let { arr ->
                        val i = if (tok.index < 0) arr.size + tok.index else tok.index
                        arr.getOrNull(i)?.let { next += it }
                    }
                    Tok.Wildcard -> when (v) {
                        is JsonArray -> next.addAll(v)
                        is JsonObject -> next.addAll(v.values)
                        else -> {}
                    }
                    is Tok.Desc -> collectDesc(v, tok.key, next, 0)
                }
            }
            cur = next
        }
        return cur
    }

    private fun tokenize(s: String): List<Tok>? {
        val toks = ArrayList<Tok>()
        var i = 0
        while (i < s.length) {
            val ch = s[i]
            when {
                ch.isWhitespace() || ch == '.' -> {
                    if (ch == '.' && i + 1 < s.length && s[i + 1] == '.') {
                        i += 2
                        val start = i
                        while (i < s.length && s[i] != '.' && s[i] != '[') i++
                        toks += Tok.Desc(s.substring(start, i).trim())
                    } else {
                        i++
                    }
                }
                ch == '[' -> {
                    val j = s.indexOf(']', i)
                    if (j < 0) return null
                    val inner = s.substring(i + 1, j).trim()
                    i = j + 1
                    when {
                        inner == "*" -> toks += Tok.Wildcard
                        inner.toIntOrNull() != null -> toks += Tok.Index(inner.toInt())
                        else -> toks += Tok.Key(inner.trim('\'', '"'))
                    }
                }
                else -> {
                    val start = i
                    while (i < s.length && s[i] != '.' && s[i] != '[') i++
                    val key = s.substring(start, i).trim()
                    if (key.isNotEmpty()) toks += Tok.Key(key)
                }
            }
        }
        return toks
    }

    private fun collectDesc(v: JsonElement, key: String, out: MutableList<JsonElement>, depth: Int) {
        if (depth > 14) return
        when (v) {
            is JsonArray -> v.forEach { collectDesc(it, key, out, depth + 1) }
            is JsonObject -> v.forEach { (k, value) ->
                if (key.isEmpty() || k == key) out += value
                collectDesc(value, key, out, depth + 1)
            }
            else -> {}
        }
    }
}

/** HTML → 段落（`<br>`、块级闭合标签换行，去掉 script/style，保留实体解码后的文本）。 */
internal fun htmlToParagraphs(html: String, baseUrl: String = ""): List<String> {
    if (html.isBlank()) return emptyList()
    val doc = runCatching { Ksoup.parse(html, baseUrl) }.getOrNull() ?: return emptyList()
    val sb = StringBuilder()
    val blocks = setOf("p", "div", "h1", "h2", "h3", "h4", "h5", "h6", "li", "tr", "blockquote", "section", "article", "figure", "dd", "dt")
    val skip = setOf("script", "style", "noscript", "head")
    fun walk(node: com.fleeksoft.ksoup.nodes.Node) {
        when (node) {
            is TextNode -> sb.append(node.text())
            is Element -> {
                val tag = node.tagName().lowercase()
                when {
                    tag in skip -> {}
                    tag == "br" -> sb.append('\n')
                    tag in blocks -> {
                        node.childNodes().forEach(::walk)
                        sb.append('\n')
                    }
                    else -> node.childNodes().forEach(::walk)
                }
            }
            else -> node.childNodes().forEach(::walk)
        }
    }
    val body = doc.body()
    if (body != null) body.childNodes().forEach(::walk) else walk(doc)
    return sb.toString()
        .replace('\u00a0', ' ')
        .replace("\r", "")
        .split('\n')
        .map { it.replace(Regex("[ \\t\\u3000]+"), " ").trim() }
        .filter { it.isNotEmpty() }
}
