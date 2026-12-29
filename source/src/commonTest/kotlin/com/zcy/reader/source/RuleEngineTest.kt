package com.zcy.reader.source

import com.fleeksoft.ksoup.Ksoup
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RuleEngineTest {

    private val base = "https://example.com/search?q=x"
    private val doc = Ksoup.parse(
        """
        <html><body>
          <div id="list">
            <dl>
              <dd class="odd"><a href="/book/1">斗破苍穹</a><span class="author">天蚕土豆</span></dd>
              <dd class="even"><a href="/book/2">凡人修仙传</a><span class="author">忘语</span></dd>
            </dl>
          </div>
          <div class="bookbox">
            <h3 class="bookname"><a href="/book/3">雪中悍刀行</a></h3>
            <div class="author">烽火戏诸侯</div>
            <div class="intro">江湖是一张珠帘。</div>
          </div>
          <div class="pages"><a href="/list_2.html">下一页</a></div>
        </body></html>
        """.trimIndent(),
        base,
    )

    @Test
    fun cssAndLegacyRules() {
        val boxes = RuleEngine.selectNodes(doc, "class.bookbox")
        assertEquals(1, boxes.size)
        val ctx = RuleContext(root = boxes[0], baseUrl = base)
        assertEquals("雪中悍刀行", RuleEngine.evalFirst("class.bookname@tag.a@text", ctx))
        assertEquals("https://example.com/book/3", RuleEngine.evalFirst("class.bookname@tag.a@href", ctx))
        assertEquals("烽火戏诸侯", RuleEngine.evalFirst("class.author@text", ctx))
        assertEquals("江湖是一张珠帘。", RuleEngine.evalFirst("class.intro@text", ctx))

        val docCtx = RuleContext(root = doc, baseUrl = base)
        assertEquals("凡人修仙传", RuleEngine.evalFirst("id.list@tag.dd.1@tag.a@text", docCtx))
        assertEquals("凡人修仙传", RuleEngine.evalFirst("id.list@tag.dd!0@tag.a@text", docCtx))
        assertEquals("雪中悍刀行", RuleEngine.evalFirst("div.bookbox h3 a@text", docCtx))
        assertEquals("斗破苍穹", RuleEngine.evalFirst("#list dd a@text", docCtx))
        assertEquals("下一页", RuleEngine.evalFirst("text.下一页@text", docCtx))
        assertEquals("https://example.com/list_2.html", RuleEngine.evalFirst("text.下一页@href", docCtx))
    }

    @Test
    fun alternativesCombineAndPostProcess() {
        val ctx = RuleContext(root = doc, baseUrl = base)
        assertEquals("江湖是一张珠帘。", RuleEngine.evalFirst("class.missing@text||class.intro@text", ctx))
        val boxCtx = RuleContext(root = RuleEngine.selectNodes(doc, "class.bookbox").first(), baseUrl = base)
        assertEquals(
            listOf("烽火戏诸侯", "雪中悍刀行"),
            RuleEngine.evalList("class.author@text&&class.bookname@tag.a@text", boxCtx),
        )
        assertEquals("江湖是一张。", RuleEngine.evalFirst("class.intro@text##珠帘", ctx))
        assertEquals("珠帘", RuleEngine.evalFirst("class.intro@text###珠帘", ctx))
        assertEquals("江湖是一张【珠帘】。", RuleEngine.evalFirst("class.intro@text##(珠帘)##【$1】", ctx))
    }

    @Test
    fun jsonPathAndJsonFields() {
        val json = Json.parseToJsonElement(
            """{"data":{"list":[{"name":"书A","author":"甲","id":11},{"name":"书B","author":"乙","id":22}]}}"""
        )
        val items = JsonPath.query(json, "${'$'}.data.list[*]")
        assertEquals(2, items.size)
        val ctx = RuleContext(baseUrl = "https://x/", json = items[0])
        assertEquals("书A", RuleEngine.evalFirst("name", ctx))
        assertEquals("书A", RuleEngine.evalFirst("${'$'}.name", ctx))
        assertEquals("书A", RuleEngine.evalFirst("@json:${'$'}.name", ctx))
        val rootCtx = RuleContext(baseUrl = "https://x/", json = json)
        assertEquals(listOf("书A", "书B"), RuleEngine.evalList("${'$'}.data.list[*].name", rootCtx))
        assertEquals(listOf("书A", "书B"), RuleEngine.evalList("@JSon:${'$'}..name", rootCtx))
        assertEquals(listOf("11", "22"), RuleEngine.evalList("${'$'}.data.list[*].id", rootCtx))
    }

    @Test
    fun htmlToParagraphsHandlesBreaksAndBlocks() {
        val paras = htmlToParagraphs(
            "<p>第一段<br>换行</p><div>第二段&nbsp;结束</div><script>var a=1;</script><p>  第三段  </p>"
        )
        assertEquals(listOf("第一段", "换行", "第二段 结束", "第三段"), paras)
    }

    @Test
    fun legadoSourceParserMapsFields() {
        val text = """
            [
              {
                "bookSourceName": "示例源",
                "bookSourceUrl": "https://example.com/",
                "bookSourceGroup": "测试",
                "enabled": true,
                "searchUrl": "/search?q={{key}}",
                "ruleSearch": {
                  "bookList": "class.bookbox",
                  "name": "class.bookname@tag.a@text",
                  "author": "class.author@text",
                  "bookUrl": "class.bookname@tag.a@href"
                },
                "ruleToc": { "chapterList": "id.list@tag.dd", "chapterName": "tag.a@text", "chapterUrl": "tag.a@href" },
                "ruleContent": { "content": "id.content@html" }
              }
            ]
        """.trimIndent()
        val sources = LegadoSourceParser.parse(text)
        assertEquals(1, sources.size)
        val s = sources[0]
        assertEquals("示例源", s.name)
        assertEquals("https://example.com", s.url)
        assertEquals("测试", s.group)
        assertEquals("class.bookname@tag.a@text", s.ruleSearch.name)
        assertEquals("id.list@tag.dd", s.ruleToc.chapterList)
        assertEquals("id.content@html", s.ruleContent.content)
        assertTrue(s.enabled)

        val wrapped = LegadoSourceParser.parse("""{"bookSource":[{"bookSourceName":"A","bookSourceUrl":"https://a.com"}]}""")
        assertEquals(1, wrapped.size)
        assertEquals("A", wrapped[0].name)
    }
}
