package com.zcy.reader.state

import androidx.compose.ui.unit.Density
import com.zcy.reader.cache.CachedChapter
import com.zcy.reader.cache.ChapterCache
import com.zcy.reader.config.ReaderConfig
import com.zcy.reader.config.ReaderFontFamily
import com.zcy.reader.config.ReaderThemeType
import com.zcy.reader.engine.TextMeasureResult
import com.zcy.reader.engine.TextMeasurer
import com.zcy.reader.model.Chapter
import com.zcy.reader.model.ChapterContent
import com.zcy.reader.model.ChapterContentLoader
import com.zcy.reader.model.ReaderBookmark
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ReaderStatePrefetchTest {

    private val density = Density(1f)
    private val measurer = FakeTextMeasurer()

    private class TestLoader(
        private val chars: (String) -> Int = { 40 },
        private val delayMs: Long = 0,
        private val failIds: Set<String> = emptySet(),
    ) : ChapterContentLoader {
        val calls = ArrayList<String>()
        private val started = HashMap<String, CompletableDeferred<Unit>>()

        fun startedDeferred(id: String): CompletableDeferred<Unit> = started.getOrPut(id) { CompletableDeferred() }

        override suspend fun load(chapterId: String): ChapterContent {
            calls.add(chapterId)
            startedDeferred(chapterId).complete(Unit)
            if (delayMs > 0) delay(delayMs)
            if (chapterId in failIds) throw IllegalStateException("network error")
            return ChapterContent("文".repeat(chars(chapterId)))
        }
    }

    private class FakeChapterCache : ChapterCache {
        val entries = HashMap<String, CachedChapter>()
        override suspend fun get(bookId: String, chapterId: String): CachedChapter? = entries["$bookId|$chapterId"]
        override suspend fun put(bookId: String, chapterId: String, content: ChapterContent, updatedAt: Long?) {
            entries["$bookId|$chapterId"] = CachedChapter(content, updatedAt)
        }
        override suspend fun clearBook(bookId: String) {
            entries.keys.filter { it.startsWith("$bookId|") }.forEach(entries::remove)
        }
        override suspend fun clearAll() = entries.clear()
    }

    private fun chapters(count: Int, updatedAt: (Int) -> Long? = { null }): List<Chapter> =
        List(count) { i -> Chapter(id = "ch$i", title = "第 ${i + 1} 章", index = i, updatedAt = updatedAt(i)) }

    private suspend fun CoroutineScope.createState(
        chapters: List<Chapter>,
        loader: ChapterContentLoader,
        cache: ChapterCache? = null,
        startChapter: Int = 0,
    ): ReaderState {
        val store = InMemoryReaderStateStore()
        if (startChapter > 0) store.saveProgress("book", ReaderProgress(startChapter, 0))
        val state = ReaderState(
            bookId = "book",
            chapters = chapters,
            loader = loader,
            store = store,
            scope = this,
            initialConfig = ReaderConfig(),
            cache = cache,
        )
        state.onLayoutSpecChanged(ReaderLayoutSpec(320, 600, density, measurer))
        state.restore()
        return state
    }

    private suspend fun awaitUntil(timeoutMs: Long = 5000, cond: () -> Boolean) {
        withTimeout(timeoutMs) {
            while (!cond()) delay(2)
        }
    }

    @Test
    fun prefetchLoadsCurrentThenPreviousThenNextWithinPerSideCap() = runBlocking<Unit> {
        val loader = TestLoader()
        val state = createState(chapters(8), loader, startChapter = 3)
        awaitUntil { state.currentChapterIndex == 3 && state.currentPageCount > 0 }
        awaitUntil { listOf(2, 1, 0, 4, 5, 6).all { state.holders[it].loadState == ChapterLoadState.DONE } }
        delay(30)

        // 当前章优先；先上后下；每侧最多 3 章
        assertEquals(
            listOf("ch3", "ch2", "ch1", "ch0", "ch4", "ch5", "ch6"),
            loader.calls,
        )
        assertEquals(ChapterLoadState.INIT, state.holders[7].loadState)
    }

    @Test
    fun charBudgetStopsSideAfterFirstChapter() = runBlocking<Unit> {
        val loader = TestLoader(chars = { 15_000 })
        val state = createState(chapters(8), loader, startChapter = 3)
        awaitUntil { state.currentChapterIndex == 3 && state.currentPageCount > 0 }
        awaitUntil { loader.calls.size >= 4 }
        delay(50)

        // 3 万字预算：上一侧 ch2(1.5万)+ch1(累计 3万) 后停；下一侧保底 1 章 ch4 后停
        assertEquals(listOf("ch3", "ch2", "ch1", "ch4"), loader.calls)
        assertEquals(ChapterLoadState.INIT, state.holders[0].loadState)
        assertEquals(ChapterLoadState.INIT, state.holders[5].loadState)
    }

    @Test
    fun seekingIntoPrefetchingChapterReusesInFlightLoad() = runBlocking<Unit> {
        val loader = TestLoader(delayMs = 200)
        val state = createState(chapters(8), loader, startChapter = 3)
        awaitUntil { state.currentChapterIndex == 3 && state.currentPageCount > 0 }
        loader.startedDeferred("ch2").await()

        state.seekToChapter(2, 0)
        awaitUntil { state.currentChapterIndex == 2 && state.currentPageCount > 0 && !state.isPreparing }
        delay(30)

        assertEquals(1, loader.calls.count { it == "ch2" }, "in-flight prefetch of ch2 must be reused, not re-requested")
        assertEquals(ChapterLoadState.DONE, state.holders[2].loadState)
        assertNotNull(state.holders[2].content)
    }

    @Test
    fun freshCacheHitSkipsLoader() = runBlocking<Unit> {
        val cache = FakeChapterCache()
        cache.put("book", "ch0", ChapterContent("缓存正文"), updatedAt = null)
        val loader = TestLoader(failIds = setOf("ch0"))
        val state = createState(chapters(1), loader, cache)
        awaitUntil { state.currentChapterIndex == 0 && state.currentPageCount > 0 }

        assertEquals("缓存正文", state.holders[0].content?.content)
        assertEquals(ChapterLoadState.DONE, state.holders[0].loadState)
        assertTrue(loader.calls.isEmpty(), "loader must not be called for a fresh cache hit")
    }

    @Test
    fun staleCacheShowsOldContentWhenRefreshFails() = runBlocking<Unit> {
        val cache = FakeChapterCache()
        cache.put("book", "ch0", ChapterContent("旧正文"), updatedAt = 1000L)
        val loader = TestLoader(failIds = setOf("ch0"))
        val state = createState(chapters(1, updatedAt = { 2000L }), loader, cache)
        awaitUntil { state.currentChapterIndex == 0 && state.currentPageCount > 0 }
        awaitUntil { loader.calls.contains("ch0") }

        assertEquals("旧正文", state.holders[0].content?.content)
        assertEquals(ChapterLoadState.DONE, state.holders[0].loadState)
        assertEquals("旧正文", cache.get("book", "ch0")?.content?.content, "failed refresh must keep the old cache entry")
    }

    @Test
    fun staleCacheRefreshesInBackgroundAndReRendersWhenChanged() = runBlocking<Unit> {
        val cache = FakeChapterCache()
        cache.put("book", "ch0", ChapterContent("旧正文"), updatedAt = 1000L)
        val loader = TestLoader()
        val state = createState(chapters(1, updatedAt = { 2000L }), loader, cache)
        awaitUntil {
            state.holders[0].content?.content == "文".repeat(40) &&
                state.holders[0].loadState == ChapterLoadState.DONE &&
                state.currentPageCount > 0
        }

        assertEquals("文".repeat(40), cache.get("book", "ch0")?.content?.content)
        assertEquals(2000L, cache.get("book", "ch0")?.updatedAt)
        assertEquals(1, loader.calls.count { it == "ch0" })
    }

    @Test
    fun lruEvictsOldestPaginationButKeepsContentInMemory() = runBlocking<Unit> {
        val loader = TestLoader(chars = { 20 })
        val state = createState(chapters(25), loader)
        awaitUntil { state.currentChapterIndex == 0 && state.currentPageCount > 0 }

        for (i in 1..24) {
            state.seekToChapter(i, 0)
            awaitUntil { state.currentChapterIndex == i && state.currentPageCount > 0 && !state.isPreparing }
            delay(5)
        }
        awaitUntil { !state.isPreparing }

        assertTrue(state.holders.count { it.pages.isNotEmpty() } <= 16, "paginated chapters must stay within LRU capacity")
        assertEquals(ChapterLoadState.DONE, state.holders[24].loadState)
        assertTrue(state.holders[0].pages.isEmpty(), "oldest chapter pagination should be evicted")
        assertNotNull(state.holders[0].content, "evicted chapter keeps its content for cheap re-layout")
        val callsOfCh0 = loader.calls.count { it == "ch0" }

        state.seekToChapter(0, 0)
        awaitUntil { state.currentChapterIndex == 0 && state.currentPageCount > 0 && !state.isPreparing }
        assertEquals(callsOfCh0, loader.calls.count { it == "ch0" }, "revisiting an evicted chapter re-layouts from memory without loader")
    }

    @Test
    fun closeOverlaysClosesPanelsBeforeBars() = runBlocking<Unit> {
        val state = createState(chapters(1), TestLoader())
        awaitUntil { state.ready && state.currentPageCount > 0 && !state.isPreparing }

        state.toggleBars()
        state.toggleSettings()
        assertTrue(state.hasOverlays)
        assertTrue(state.closeOverlays())
        assertFalse(state.showSettings)
        assertTrue(state.showBars)
        assertTrue(state.closeOverlays())
        assertFalse(state.showBars)
        assertFalse(state.closeOverlays())
    }

    @Test
    fun persistenceWritesSurviveScopeCancellation() = runBlocking<Unit> {
        val gate = CompletableDeferred<Unit>()
        val savedProgress = AtomicReference<ReaderProgress?>(null)
        val savedBookmarks = AtomicReference<List<ReaderBookmark>>(emptyList())
        val savedConfig = AtomicReference<ReaderConfig?>(null)
        val store = object : ReaderStateStore {
            override suspend fun loadSettings(): ReaderConfig? = null
            override suspend fun saveSettings(config: ReaderConfig) {
                gate.await()
                savedConfig.set(config)
            }
            override suspend fun loadProgress(bookId: String): ReaderProgress? = null
            override suspend fun saveProgress(bookId: String, progress: ReaderProgress) {
                gate.await()
                savedProgress.set(progress)
            }
            override suspend fun loadBookmarks(bookId: String): List<ReaderBookmark> = emptyList()
            override suspend fun saveBookmarks(bookId: String, bookmarks: List<ReaderBookmark>) {
                gate.await()
                savedBookmarks.set(bookmarks)
            }
        }
        val job = SupervisorJob()
        val scope = CoroutineScope(job + Dispatchers.Default)
        val state = ReaderState(
            bookId = "book",
            chapters = chapters(2),
            loader = TestLoader(),
            store = store,
            scope = scope,
            initialConfig = ReaderConfig(),
        )
        state.onLayoutSpecChanged(ReaderLayoutSpec(320, 600, density, measurer))
        state.restore()
        awaitUntil { state.ready && state.currentPageCount > 0 && !state.isPreparing }

        state.updateConfig(state.config.copy(theme = ReaderThemeType.DARK))
        state.toggleBookmark()
        state.seekToChapter(1, 0)
        awaitUntil { state.seekRequest?.chapterIndex == 1 }
        state.onSeekHandled(state.seekRequest!!)

        // 模拟离开阅读页：取消作用域后再放行被阻塞的写入，三项写入都应完成
        scope.cancel()
        gate.complete(Unit)
        awaitUntil {
            savedProgress.get() != null && savedBookmarks.get().isNotEmpty() && savedConfig.get() != null
        }
        assertEquals(ReaderProgress(1, 0), savedProgress.get())
        assertEquals(1, savedBookmarks.get().size)
        assertEquals(ReaderThemeType.DARK, savedConfig.get()?.theme)
    }

    private class FakeTextMeasurer : TextMeasurer {
        private var textSize = 0f

        override fun measure(
            text: String,
            textSize: Float,
            maxWidth: Int,
            letterSpacing: Float,
            fontFamily: ReaderFontFamily,
        ): TextMeasureResult {
            this.textSize = textSize
            val charWidth = textSize * 0.5f
            val perLine = (maxWidth / charWidth).toInt().coerceAtLeast(1)
            val lines = (text.length + perLine - 1) / perLine
            val lineHeight = (textSize * 1.4f).roundToInt()
            return TextMeasureResult(
                lineCount = lines,
                lineStarts = IntArray(lines) { it * perLine },
                lineEnds = IntArray(lines) { minOf((it + 1) * perLine, text.length) },
                lineTops = IntArray(lines) { it * lineHeight },
                lineBottoms = IntArray(lines) { (it + 1) * lineHeight },
                lineLefts = FloatArray(lines),
                lineRights = FloatArray(lines) { (minOf((it + 1) * perLine, text.length) - it * perLine) * charWidth },
                height = lines * lineHeight,
            )
        }

        override fun measureChar(c: Char, fontFamily: ReaderFontFamily): Float = textSize * 0.5f
    }
}
