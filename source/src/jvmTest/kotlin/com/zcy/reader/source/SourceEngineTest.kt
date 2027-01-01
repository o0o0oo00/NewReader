package com.zcy.reader.source

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import java.net.InetSocketAddress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SourceEngineTest {

    private suspend fun withServer(block: suspend (baseUrl: String) -> Unit) {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        fun html(path: String, body: (String) -> String) {
            server.createContext(path) { ex ->
                val text = body(ex.requestURI.rawQuery.orEmpty())
                val bytes = text.toByteArray(Charsets.UTF_8)
                ex.responseHeaders.add("Content-Type", "text/html; charset=utf-8")
                ex.sendResponseHeaders(200, bytes.size.toLong())
                ex.responseBody.use { it.write(bytes) }
            }
        }
        html("/search") { query ->
            """
            <html><body>
              <div class="bookbox">
                <h3 class="bookname"><a href="/book/1/">测试之书</a></h3>
                <div class="author">作者甲</div>
                <div class="intro">一段简介</div>
              </div>
              <div class="bookbox">
                <h3 class="bookname"><a href="/book/2/">另一本书</a></h3>
                <div class="author">作者乙</div>
              </div>
              <!-- query=$query -->
            </body></html>
            """.trimIndent()
        }
        html("/book/1/") {
            """
            <html><body>
              <div id="list"><dl>
                <dd><a href="/book/1/1.html">第一章 开端</a></dd>
                <dd><a href="/book/1/2.html">第二章 发展</a></dd>
              </dl></div>
            </body></html>
            """.trimIndent()
        }
        html("/book/1/1.html") {
            """
            <html><body>
              <div id="content">第一段<br>第二段<br><br>第三段&nbsp;结束<script>ad()</script></div>
            </body></html>
            """.trimIndent()
        }
        fun json(path: String, body: (String) -> String) {
            server.createContext(path) { ex ->
                val bytes = body(ex.requestURI.rawQuery.orEmpty()).toByteArray(Charsets.UTF_8)
                ex.responseHeaders.add("Content-Type", "application/json; charset=utf-8")
                ex.sendResponseHeaders(200, bytes.size.toLong())
                ex.responseBody.use { it.write(bytes) }
            }
        }
        json("/api/search") {
            """{"code":200,"data":[
              {"book_id":"b1","title":"JSON之书","author_name":"作者丙","intro":"JSON 简介","category_name":"玄幻","status":50},
              {"book_id":"b2","title":"另一本 JSON 书","author_name":"作者丁","intro":"","category_name":"仙侠","status":30}
            ]}"""
        }
        json("/api/book/b1") { """{"code":200,"data":{"book_id":"b1","title":"JSON之书"}}""" }
        json("/api/book/b1/chapters") {
            """{"code":200,"data":[
              {"book_id":"b1","chapter_id":"c1","chapter_title":"正文卷 第一章 开始","update_time":1700000000},
              {"book_id":"b1","chapter_id":"c2","chapter_title":"第二章 继续"}
            ]}"""
        }
        json("/api/book/b1/chapters/c1") { """{"code":200,"data":{"content":"JSON 第一段。\nJSON 第二段。"}}""" }
        html("/book/3/") {
            """
            <html><body>
              <div id="list"><dl>
                <dd><a href="/book/3/1.html">第一章 上</a></dd>
              </dl></div>
              <a class="next" href="/book/3/index_2.html">下一页</a>
            </body></html>
            """.trimIndent()
        }
        html("/book/3/index_2.html") {
            """
            <html><body>
              <div id="list"><dl>
                <dd><a href="/book/3/1.html">第一章 上</a></dd>
                <dd><a href="/book/3/2.html">第二章 下</a></dd>
              </dl></div>
              <a class="next" href="/book/3/">返回第一页</a>
            </body></html>
            """.trimIndent()
        }
        html("/book/3/1.html") {
            """
            <html><body>
              <div id="content"><p>第一页第一段</p><p>第一页第二段</p></div>
              <a class="next" href="1_2.html">下一页</a>
            </body></html>
            """.trimIndent()
        }
        html("/book/3/1_2.html") {
            """
            <html><body>
              <div id="content"><p>第二页第一段</p></div>
            </body></html>
            """.trimIndent()
        }
        server.start()
        try {
            block("http://127.0.0.1:${server.address.port}")
        } finally {
            server.stop(0)
        }
    }

    private fun source(baseUrl: String) = BookSource(
        name = "本地测试源",
        url = baseUrl,
        searchUrl = "/search?q={{key}}",
        ruleSearch = SearchRule(
            bookList = "class.bookbox",
            name = "class.bookname@tag.a@text",
            author = "class.author@text",
            bookUrl = "class.bookname@tag.a@href",
            intro = "class.intro@text",
        ),
        ruleToc = TocRule(
            chapterList = "id.list@tag.dd",
            chapterName = "tag.a@text",
            chapterUrl = "tag.a@href",
        ),
        ruleContent = ContentRule(content = "id.content@html"),
    )

    @Test
    fun searchTocAndContentEndToEnd() = runBlocking {
        withServer { base ->
            val engine = SourceEngine()
            val src = source(base)

            val results = engine.search(src, "测试 书")
            assertEquals(2, results.size)
            val first = results[0]
            assertEquals("测试之书", first.name)
            assertEquals("作者甲", first.author)
            assertEquals("一段简介", first.intro)
            assertEquals("$base/book/1/", first.bookUrl)
            assertEquals("本地测试源", first.sourceName)
            assertEquals("另一本书", results[1].name)
            assertEquals("作者乙", results[1].author)

            val chapters = engine.toc(src, first.bookUrl)
            assertEquals(listOf("第一章 开端", "第二章 发展"), chapters.map { it.title })
            assertEquals("$base/book/1/2.html", chapters[1].url)

            val content = engine.content(src, chapters[0].url)
            assertEquals("第一段\n第二段\n第三段 结束", content)
            assertTrue(content.isNotBlank())
        }
    }

    private fun jsonSource(baseUrl: String) = BookSource(
        name = "JSON 测试源",
        url = baseUrl,
        searchUrl = "/api/search?keyword={{key}}&pi={{page}}&ps=30",
        ruleSearch = SearchRule(
            bookList = "$.data",
            name = "$.title",
            author = "$.author_name",
            bookUrl = "/api/book/{{$.book_id}}",
            intro = "$.intro",
            kind = "{{$.category_name}},{{$.status}}@js:result.replace(/50/,'完结')",
        ),
        ruleBookInfo = BookInfoRule(init = "$.data", tocUrl = "/api/book/{{$.book_id}}/chapters?paging=0"),
        ruleToc = TocRule(
            chapterList = "$.data",
            chapterName = "$.chapter_title##正文卷 ",
            chapterUrl = "/api/book/{{$.book_id}}/chapters/{{$.chapter_id}}",
            updateTime = "$.update_time",
        ),
        ruleContent = ContentRule(content = "$.data.content"),
    )

    @Test
    fun jsonApiSourceWithTemplatesAndTocUrl() = runBlocking {
        withServer { base ->
            val engine = SourceEngine()
            val src = jsonSource(base)

            val results = engine.search(src, "JSON")
            assertEquals(2, results.size)
            val first = results[0]
            assertEquals("JSON之书", first.name)
            assertEquals("作者丙", first.author)
            assertEquals("JSON 简介", first.intro)
            assertEquals("JSON 测试源", first.sourceName)
            assertEquals("$base/api/book/b1", first.bookUrl)
            // @js: 后缀被忽略，保留模板替换后的前缀
            assertEquals("玄幻,50", first.kind)

            val chapters = engine.toc(src, first.bookUrl)
            assertEquals(listOf("第一章 开始", "第二章 继续"), chapters.map { it.title })
            assertEquals("$base/api/book/b1/chapters/c1", chapters[0].url)
            assertEquals(1_700_000_000_000L, chapters[0].updatedAt)
            assertNull(chapters[1].updatedAt)

            val content = engine.content(src, chapters[0].url)
            assertEquals("JSON 第一段。\nJSON 第二段。", content)
        }
    }

    @Test
    fun nextTocUrlAndNextContentUrlPaginateWithoutLoops() = runBlocking {
        withServer { base ->
            val engine = SourceEngine()
            val src = source(base).copy(
                ruleToc = TocRule(
                    chapterList = "id.list@tag.dd",
                    chapterName = "tag.a@text",
                    chapterUrl = "tag.a@href",
                    nextTocUrl = "a.next@href",
                ),
                ruleContent = ContentRule(content = "id.content@html", nextContentUrl = "a.next@href"),
            )

            // 目录两页合并，第二页重复的第一章按 URL 去重，指向第一页的“下一页”不会死循环
            val chapters = engine.toc(src, "$base/book/3/")
            assertEquals(listOf("第一章 上", "第二章 下"), chapters.map { it.title })
            assertEquals("$base/book/3/2.html", chapters[1].url)

            // 正文两页合并
            val content = engine.content(src, chapters[0].url)
            assertEquals("第一页第一段\n第一页第二段\n第二页第一段", content)
        }
    }
}
