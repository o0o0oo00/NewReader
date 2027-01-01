package com.zcy.reader.state

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.zcy.reader.cache.CachedChapter
import com.zcy.reader.cache.ChapterCache
import com.zcy.reader.cache.isCachedChapterStale
import com.zcy.reader.config.ReaderConfig
import com.zcy.reader.config.ReaderThemeType
import com.zcy.reader.engine.CHAPTER_TITLE_AREA_DP
import com.zcy.reader.engine.TextMeasurer
import com.zcy.reader.engine.layoutPages
import com.zcy.reader.event.ReaderEvent
import com.zcy.reader.model.Chapter
import com.zcy.reader.model.ChapterContent
import com.zcy.reader.model.ChapterContentLoader
import com.zcy.reader.model.PageInfo
import com.zcy.reader.model.ParagraphComment
import com.zcy.reader.model.ReaderBookmark
import com.zcy.reader.model.SelectionInfo
import com.zcy.reader.model.TextChar
import com.zcy.reader.model.TextLine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

internal enum class ChapterLoadState { INIT, LOADING, DONE, ERROR }

@Stable
internal class ChapterHolder(val chapter: Chapter) {
    var pages: List<PageInfo> by mutableStateOf(emptyList())
    var loadState: ChapterLoadState by mutableStateOf(ChapterLoadState.INIT)
    var errorMessage: String? by mutableStateOf(null)

    /** 正文缓存：字号/行距变化只重排版，不重新调用宿主加载器。 */
    var content: ChapterContent? = null
}

internal data class ReaderLayoutSpec(
    val widthPx: Int,
    val heightPx: Int,
    val density: Density,
    val measurer: TextMeasurer,
)

internal data class SeekRequest(
    val chapterIndex: Int,
    val pageIndex: Int,
    val token: Long,
    val animated: Boolean = false,
)

/**
 * 阅读会话状态：持有设置、章节分页缓存、当前进度、书签与加载任务。
 * 所有可变状态均在主线程（Compose 作用域）更新。
 */
@Stable
internal class ReaderState(
    val bookId: String,
    val chapters: List<Chapter>,
    private val loader: ChapterContentLoader,
    private val store: ReaderStateStore?,
    private val scope: CoroutineScope,
    initialConfig: ReaderConfig,
    private val cache: ChapterCache? = null,
) {
    var config by mutableStateOf(initialConfig)
        private set

    val holders: SnapshotStateList<ChapterHolder> = mutableStateListOf<ChapterHolder>().also { list ->
        chapters.forEach { list.add(ChapterHolder(it)) }
    }

    var layoutSpec by mutableStateOf<ReaderLayoutSpec?>(null)
        private set

    var currentChapterIndex by mutableIntStateOf(0)
        private set

    var currentPageIndex by mutableIntStateOf(0)
        private set

    var currentPageCount by mutableIntStateOf(0)
        private set

    var seekRequest by mutableStateOf<SeekRequest?>(null)
        private set

    var showSettings by mutableStateOf(false)
        private set

    var showToc by mutableStateOf(false)
        private set

    var showBookmarks by mutableStateOf(false)
        private set

    var showBars by mutableStateOf(false)
        private set

    var selectedInfo by mutableStateOf<SelectionInfo?>(null)
        private set

    var bookmarks by mutableStateOf<List<ReaderBookmark>>(emptyList())
        private set

    /** 设置与阅读进度恢复完成。 */
    var ready by mutableStateOf(false)
        private set

    /** 当前章正在加载或重新排版，章节列表尚不可用于定位。 */
    var isPreparing by mutableStateOf(false)
        private set

    var onEvent: ((ReaderEvent) -> Unit)? = null

    private var restoreCompleted = false
    private var pendingSeek by mutableStateOf<SeekRequest?>(null)
    private var anchorParagraph: Int? = null
    private var restoredPage = 0
    private var lastSavedProgress: ReaderProgress? = null
    private var seekToken = 0L
    private var prepareToken = 0L
    /** 每次整体重排（改字号/行距/视口）自增，用于丢弃旧排版规格下的在途加载结果。 */
    private var loadGeneration = 0
    /** 进行中的章节加载，按章共享：预取中的章被切到时直接接上同一个任务，不重复请求。 */
    private val inflight = HashMap<Int, Deferred<List<PageInfo>>>()
    /** 内存中保留分页结果的章节（LRU，最近访问在尾部）；只淘汰分页，正文留在 holder.content 里。 */
    private val pageLru = ArrayDeque<Int>()
    /** 正在后台刷新的过期缓存章节，避免同一章重复刷新。 */
    private val refreshing = HashSet<Int>()
    private var stateJob: Job? = null
    private var prefetchJob: Job? = null

    val currentChapter: Chapter? get() = chapters.getOrNull(currentChapterIndex)

    val isSeeking: Boolean get() = pendingSeek != null

    val isCurrentPageBookmarked: Boolean
        get() {
            val paragraph = currentPage()?.lines?.firstOrNull()?.paragraphIndex ?: return false
            return bookmarks.any {
                it.chapterIndex == currentChapterIndex && it.paragraphIndex == paragraph
            }
        }

    fun restore() {
        if (restoreCompleted) return
        scope.launch {
            val savedConfig = runCatching { store?.loadSettings() }.getOrNull()
            if (savedConfig != null) config = savedConfig
            val progress = runCatching { store?.loadProgress(bookId) }.getOrNull()
            bookmarks = runCatching { store?.loadBookmarks(bookId) }.getOrNull().orEmpty()
            if (chapters.isNotEmpty()) {
                currentChapterIndex = (progress?.chapterIndex ?: 0).coerceIn(0, chapters.lastIndex)
                restoredPage = (progress?.pageIndex ?: 0).coerceAtLeast(0)
                lastSavedProgress = progress?.let { ReaderProgress(currentChapterIndex, restoredPage) }
            }
            restoreCompleted = true
            ready = true
            if (layoutSpec != null) {
                relayoutCurrent(anchorParagraph = null, restorePage = restoredPage)
            }
        }
    }

    fun onLayoutSpecChanged(spec: ReaderLayoutSpec) {
        val old = layoutSpec
        if (old == spec) return
        layoutSpec = spec
        if (!restoreCompleted) return
        if (old == null) {
            relayoutCurrent(anchorParagraph = null, restorePage = restoredPage)
        } else {
            relayoutCurrent(anchorParagraph = anchorParagraph, restorePage = null)
        }
    }

    private fun relayoutCurrent(anchorParagraph: Int?, restorePage: Int?) {
        val spec = layoutSpec ?: return
        if (chapters.isEmpty()) return
        prefetchJob?.cancel()
        prefetchJob = null
        stateJob?.cancel()
        cancelInflight()
        for (holder in holders) {
            holder.pages = emptyList()
            holder.loadState = ChapterLoadState.INIT
            holder.errorMessage = null
        }
        pageLru.clear()
        pendingSeek = null
        seekRequest = null

        val ci = currentChapterIndex.coerceIn(0, chapters.lastIndex)
        val token = beginPreparing()
        stateJob = scope.launch {
            try {
                val pages = loadChapterPages(ci, spec)
                if (pages.isEmpty()) return@launch
                var page = restorePage ?: 0
                if (restorePage == null && anchorParagraph != null) {
                    val found = pages.indexOfFirst { pageInfo ->
                        pageInfo.lines.any { it.paragraphIndex == anchorParagraph }
                    }
                    if (found >= 0) page = found
                }
                emitSeek(ci, page.coerceIn(0, pages.lastIndex))
                prefetchNeighbors(ci, spec)
            } finally {
                endPreparing(token)
            }
        }
    }

    private fun beginPreparing(): Long {
        isPreparing = true
        return ++prepareToken
    }

    private fun endPreparing(token: Long) {
        if (prepareToken == token) isPreparing = false
    }

    private fun cancelInflight() {
        loadGeneration++
        inflight.values.forEach { it.cancel() }
        inflight.clear()
    }

    /**
     * 加载并排版一章。同一章同一时刻只有一个在途任务：任何调用方（当前章、预取）都共享它，
     * 预取到一半被切到该章时直接接上等待，不会取消重来。
     */
    private suspend fun loadChapterPages(chapterIndex: Int, spec: ReaderLayoutSpec): List<PageInfo> {
        val holder = holders[chapterIndex]
        if (holder.loadState == ChapterLoadState.DONE && holder.pages.isNotEmpty()) {
            return holder.pages
        }
        inflight[chapterIndex]?.let { return it.await() }
        val gen = loadGeneration
        val job = scope.async { loadChapterPagesInternal(chapterIndex, spec, gen) }
        inflight[chapterIndex] = job
        job.invokeOnCompletion { if (inflight[chapterIndex] === job) inflight.remove(chapterIndex) }
        return job.await()
    }

    private suspend fun loadChapterPagesInternal(
        chapterIndex: Int,
        spec: ReaderLayoutSpec,
        gen: Int,
    ): List<PageInfo> {
        val holder = holders[chapterIndex]
        holder.loadState = ChapterLoadState.LOADING
        holder.errorMessage = null
        try {
            val content = fetchContent(chapterIndex)
            if (gen != loadGeneration) return emptyList()
            val cfg = config
            val topPadding = with(spec.density) { cfg.topFixedPaddingDp.dp.roundToPx() }
            val bottomPadding = with(spec.density) { cfg.bottomAdPaddingDp.dp.roundToPx() }
            val titleArea = with(spec.density) { CHAPTER_TITLE_AREA_DP.dp.roundToPx() }
            val pages = layoutPages(
                content = content.content,
                textConfig = cfg.textConfig,
                measurer = spec.measurer,
                density = spec.density,
                viewportWidthPx = spec.widthPx,
                viewportHeightPx = spec.heightPx,
                topPaddingPx = topPadding,
                bottomPaddingPx = bottomPadding,
                firstPageTopPaddingPx = titleArea,
                paragraphComments = content.paragraphComments,
                commentedSentenceIndices = content.commentedSentenceIndices,
            )
            if (gen != loadGeneration) return emptyList()
            if (pages.isEmpty()) {
                holder.pages = emptyList()
                holder.loadState = ChapterLoadState.ERROR
                holder.errorMessage = "章节内容为空"
                return emptyList()
            }
            holder.pages = pages
            holder.loadState = ChapterLoadState.DONE
            touchPageLru(chapterIndex)
            return pages
        } catch (e: CancellationException) {
            if (gen == loadGeneration) holder.loadState = ChapterLoadState.INIT
            throw e
        } catch (e: Exception) {
            if (gen == loadGeneration) {
                holder.pages = emptyList()
                holder.loadState = ChapterLoadState.ERROR
                holder.errorMessage = e.message?.takeIf { it.isNotBlank() } ?: "加载失败"
            }
            return emptyList()
        }
    }

    /**
     * 取章节正文：内存里已有直接用；否则查本地缓存（命中即用，过期先展示旧内容再后台刷新）；
     * 未命中才调用宿主 loader，成功后写入缓存。
     */
    private suspend fun fetchContent(chapterIndex: Int): ChapterContent {
        val holder = holders[chapterIndex]
        holder.content?.let { return it }
        val chapter = holder.chapter
        val cache = this.cache
        val cached: CachedChapter? = if (cache != null) {
            runCatching { cache.get(bookId, chapter.id) }.getOrNull()
        } else {
            null
        }
        if (cached != null) {
            holder.content = cached.content
            if (isCachedChapterStale(cached, chapter.updatedAt)) refreshStaleChapter(chapterIndex)
            return cached.content
        }
        val loaded = loader.load(chapter.id)
        holder.content = loaded
        if (cache != null) runCatching { cache.put(bookId, chapter.id, loaded, chapter.updatedAt) }
        return loaded
    }

    /** 缓存过期时先展示旧内容，后台重新拉取；内容有变化就刷新缓存并在读到时重排当前章。 */
    private fun refreshStaleChapter(chapterIndex: Int) {
        if (!refreshing.add(chapterIndex)) return
        val chapter = chapters[chapterIndex]
        scope.launch {
            try {
                val loaded = try {
                    loader.load(chapter.id)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                } ?: return@launch
                runCatching { cache?.put(bookId, chapter.id, loaded, chapter.updatedAt) }
                val holder = holders[chapterIndex]
                if (loaded != holder.content) {
                    holder.content = loaded
                    if (holder.loadState == ChapterLoadState.DONE) {
                        holder.pages = emptyList()
                        holder.loadState = ChapterLoadState.INIT
                        holder.errorMessage = null
                        pageLru.remove(chapterIndex)
                        if (chapterIndex == currentChapterIndex && restoreCompleted) {
                            relayoutCurrent(anchorParagraph = anchorParagraph, restorePage = null)
                        }
                    }
                }
            } finally {
                refreshing.remove(chapterIndex)
            }
        }
    }

    private fun touchPageLru(chapterIndex: Int) {
        pageLru.remove(chapterIndex)
        pageLru.addLast(chapterIndex)
        var guard = pageLru.size
        while (pageLru.size > MAX_CACHED_CHAPTERS && guard-- > 0) {
            val victim = pageLru.removeFirst()
            if (victim == currentChapterIndex) {
                pageLru.addLast(victim)
                continue
            }
            val holder = holders.getOrNull(victim) ?: continue
            if (holder.loadState == ChapterLoadState.DONE) {
                holder.pages = emptyList()
                holder.loadState = ChapterLoadState.INIT
            }
        }
    }

    private fun emitSeek(chapterIndex: Int, pageIndex: Int, animated: Boolean = false) {
        val request = SeekRequest(chapterIndex, pageIndex, ++seekToken, animated)
        pendingSeek = request
        seekRequest = request
        val holder = holders.getOrNull(chapterIndex)
        val previousChapter = currentChapterIndex
        currentChapterIndex = chapterIndex
        currentPageIndex = pageIndex
        if (holder != null && holder.pages.isNotEmpty()) touchPageLru(chapterIndex)
        currentPageCount = holder?.pages?.size ?: 0
        anchorParagraph = holder?.pages?.getOrNull(pageIndex)?.lines?.firstOrNull()?.paragraphIndex
        if (previousChapter != chapterIndex) {
            chapters.getOrNull(chapterIndex)?.let { onEvent?.invoke(ReaderEvent.ChapterChanged(chapterIndex, it)) }
        }
    }

    fun onSeekHandled(request: SeekRequest) {
        if (pendingSeek?.token != request.token) return
        pendingSeek = null
        applyVisible(request.chapterIndex, request.pageIndex)
    }

    /** 翻页动画被用户手势或新的跳转打断：丢弃待定位状态，等待列表滚动结束后按实际位置同步。 */
    fun onSeekCancelled(request: SeekRequest) {
        if (pendingSeek?.token == request.token) pendingSeek = null
    }

    fun onVisiblePageChanged(chapterIndex: Int, pageIndex: Int) {
        if (!ready || pendingSeek != null) return
        val holder = holders.getOrNull(chapterIndex) ?: return
        if (holder.pages.isEmpty()) {
            if (stateJob?.isActive == true) return
            if (holder.loadState == ChapterLoadState.INIT || holder.loadState == ChapterLoadState.ERROR) {
                seekToChapter(chapterIndex, 0)
            }
            return
        }
        applyVisible(chapterIndex, pageIndex)
    }

    private fun applyVisible(chapterIndex: Int, pageIndex: Int) {
        val holder = holders.getOrNull(chapterIndex) ?: return
        val pages = holder.pages
        if (pages.isEmpty()) return
        val page = pageIndex.coerceIn(0, pages.lastIndex)
        currentChapterIndex = chapterIndex
        currentPageIndex = page
        currentPageCount = pages.size
        anchorParagraph = pages[page].lines.firstOrNull()?.paragraphIndex ?: anchorParagraph
        persistProgressIfChanged()
    }

    fun seekToChapter(chapterIndex: Int, pageIndex: Int = 0, paragraphIndex: Int? = null) {
        val spec = layoutSpec ?: return
        if (chapters.isEmpty() || !restoreCompleted) return
        val ci = chapterIndex.coerceIn(0, chapters.lastIndex)
        showToc = false
        showBookmarks = false
        prefetchJob?.cancel()
        prefetchJob = null
        stateJob?.cancel()
        pendingSeek = null
        seekRequest = null
        if (currentChapterIndex != ci) {
            currentChapterIndex = ci
            currentPageIndex = 0
            currentPageCount = 0
            anchorParagraph = null
            if (selectedInfo != null) updateSelectedInfo(null)
            chapters.getOrNull(ci)?.let { onEvent?.invoke(ReaderEvent.ChapterChanged(ci, it)) }
        }
        val holder = holders[ci]
        val token = beginPreparing()
        stateJob = scope.launch {
            try {
                val pages = if (holder.loadState == ChapterLoadState.DONE && holder.pages.isNotEmpty()) {
                    holder.pages
                } else {
                    loadChapterPages(ci, spec)
                }
                if (pages.isEmpty()) return@launch
                var targetPage = pageIndex
                if (paragraphIndex != null) {
                    val found = pages.indexOfFirst { pageInfo ->
                        pageInfo.lines.any { it.paragraphIndex == paragraphIndex }
                    }
                    if (found >= 0) targetPage = found
                }
                emitSeek(ci, targetPage.coerceIn(0, pages.lastIndex))
                prefetchNeighbors(ci, spec)
            } finally {
                endPreparing(token)
            }
        }
    }

    private fun canTurnPage(): Boolean {
        if (!restoreCompleted || isPreparing) return false
        val pending = pendingSeek ?: return true
        // 连续快速翻页时允许新的翻页覆盖仍在播放的翻页动画，其他定位（恢复/跳章）期间忽略。
        return pending.animated && pending.chapterIndex == currentChapterIndex
    }

    fun goToNextPage() {
        if (!canTurnPage()) return
        val pages = holders.getOrNull(currentChapterIndex)?.pages ?: return
        if (pages.isEmpty()) return
        if (currentPageIndex + 1 < pages.size) {
            emitSeek(currentChapterIndex, currentPageIndex + 1, animated = true)
        } else if (currentChapterIndex + 1 < chapters.size) {
            seekToChapter(currentChapterIndex + 1, 0)
        }
    }

    fun goToPreviousPage() {
        if (!canTurnPage()) return
        val pages = holders.getOrNull(currentChapterIndex)?.pages ?: return
        if (pages.isEmpty()) return
        if (currentPageIndex > 0) {
            emitSeek(currentChapterIndex, currentPageIndex - 1, animated = true)
        } else if (currentChapterIndex > 0) {
            // 目标页超出范围时 seekToChapter 会收敛到上一章最后一页
            seekToChapter(currentChapterIndex - 1, Int.MAX_VALUE)
        }
    }

    fun retryChapter(chapterIndex: Int) {
        val holder = holders.getOrNull(chapterIndex) ?: return
        holder.loadState = ChapterLoadState.INIT
        holder.errorMessage = null
        seekToChapter(chapterIndex, if (chapterIndex == currentChapterIndex) currentPageIndex else 0)
    }

    private fun prefetchNeighbors(chapterIndex: Int, spec: ReaderLayoutSpec) {
        prefetchJob?.cancel()
        prefetchJob = scope.launch {
            var charsUsed = 0
            // 先上后下：往上回翻最容易瞬间看到加载中，往下翻通常还有阅读时间。
            // 双上限：每侧最多 PREFETCH_MAX_CHAPTERS_PER_SIDE 章、两侧累计正文不超过 PREFETCH_MAX_CHARS 字；
            // 每侧至少预取 1 章（长章单独超过字数上限也预），但不超过每侧章数上限。
            for (step in intArrayOf(-1, 1)) {
                var count = 0
                for (offset in 1..PREFETCH_MAX_CHAPTERS_PER_SIDE) {
                    if (count > 0 && charsUsed >= PREFETCH_MAX_CHARS) break
                    val idx = chapterIndex + step * offset
                    if (idx !in chapters.indices) break
                    val holder = holders[idx]
                    if (holder.loadState != ChapterLoadState.DONE || holder.pages.isEmpty()) {
                        if (loadChapterPages(idx, spec).isEmpty()) break
                    }
                    charsUsed += holder.content?.content?.length ?: 0
                    count++
                }
            }
        }
    }

    fun updateConfig(newConfig: ReaderConfig) {
        val old = config
        if (old == newConfig) return
        config = newConfig
        store?.let { stateStore ->
            // NonCancellable：离开阅读页时作用域会被取消，未完成的写入仍需落盘
            scope.launch { withContext(NonCancellable) { runCatching { stateStore.saveSettings(newConfig) } } }
        }
        val layoutChanged = old.textConfig != newConfig.textConfig ||
            old.topFixedPaddingDp != newConfig.topFixedPaddingDp ||
            old.bottomAdPaddingDp != newConfig.bottomAdPaddingDp
        if (layoutChanged) {
            relayoutCurrent(anchorParagraph = anchorParagraph, restorePage = null)
        } else if (old.readingMode != newConfig.readingMode) {
            val holder = holders.getOrNull(currentChapterIndex)
            if (holder != null && holder.pages.isNotEmpty()) {
                emitSeek(currentChapterIndex, currentPageIndex)
            }
        }
    }

    fun setBrightness(value: Float) {
        updateConfig(config.copy(brightness = value.coerceIn(0.05f, 1f)))
    }

    fun toggleSettings() {
        showSettings = !showSettings
        if (showSettings) {
            showToc = false
            showBookmarks = false
        }
    }

    fun toggleToc() {
        showToc = !showToc
        if (showToc) {
            showSettings = false
            showBookmarks = false
        }
    }

    fun toggleBookmarksSheet() {
        showBookmarks = !showBookmarks
        if (showBookmarks) {
            showSettings = false
            showToc = false
        }
    }

    fun toggleBars() {
        showBars = !showBars
    }

    /** 系统返回：先关闭打开的面板，再收起菜单栏；返回 true 表示已消费。 */
    fun closeOverlays(): Boolean {
        if (showSettings || showToc || showBookmarks) {
            showSettings = false
            showToc = false
            showBookmarks = false
            return true
        }
        if (showBars) {
            showBars = false
            return true
        }
        return false
    }

    val hasOverlays: Boolean
        get() = showSettings || showToc || showBookmarks || showBars

    fun toggleNightMode() {
        val theme = if (config.theme == ReaderThemeType.DARK) ReaderThemeType.LIGHT else ReaderThemeType.DARK
        updateConfig(config.copy(theme = theme))
    }

    fun handleEmptyAreaTap() {
        if (selectedInfo != null) updateSelectedInfo(null)
        toggleBars()
        onEvent?.invoke(ReaderEvent.EmptyAreaTap)
    }

    fun updateSelectedInfo(info: SelectionInfo?) {
        selectedInfo = info
        onEvent?.invoke(ReaderEvent.SelectionChanged(info))
    }

    fun notifyParagraphCommentClick(comment: ParagraphComment) {
        onEvent?.invoke(ReaderEvent.ParagraphCommentClick(comment))
    }

    fun notifySentenceCommentClick(line: TextLine, char: TextChar) {
        onEvent?.invoke(ReaderEvent.SentenceCommentClick(line.paragraphIndex, char.sentenceIndex, char.char))
    }

    fun toggleBookmark() {
        val holder = holders.getOrNull(currentChapterIndex) ?: return
        val page = holder.pages.getOrNull(currentPageIndex) ?: return
        val paragraph = page.lines.firstOrNull()?.paragraphIndex ?: return
        val existing = bookmarks.indexOfFirst {
            it.chapterIndex == currentChapterIndex && it.paragraphIndex == paragraph
        }
        val updated = if (existing >= 0) {
            bookmarks.filterIndexed { index, _ -> index != existing }
        } else {
            bookmarks + ReaderBookmark(
                chapterIndex = currentChapterIndex,
                chapterTitle = holder.chapter.title,
                paragraphIndex = paragraph,
                excerpt = excerptOf(page),
            )
        }
        persistBookmarks(updated)
    }

    fun removeBookmark(bookmark: ReaderBookmark) {
        persistBookmarks(
            bookmarks.filterNot {
                it.chapterIndex == bookmark.chapterIndex && it.paragraphIndex == bookmark.paragraphIndex
            }
        )
    }

    fun seekToBookmark(bookmark: ReaderBookmark) {
        seekToChapter(bookmark.chapterIndex, 0, bookmark.paragraphIndex)
    }

    private fun persistBookmarks(updated: List<ReaderBookmark>) {
        bookmarks = updated
        store?.let { stateStore ->
            scope.launch { withContext(NonCancellable) { runCatching { stateStore.saveBookmarks(bookId, updated) } } }
        }
    }

    private fun currentPage(): PageInfo? =
        holders.getOrNull(currentChapterIndex)?.pages?.getOrNull(currentPageIndex)

    private fun excerptOf(page: PageInfo): String {
        val text = page.lines.take(2).joinToString("") { it.text }
            .trim { it == '\u3000' || it == ' ' || it == '\n' }
        return if (text.length > 40) text.take(40) + "…" else text
    }

    private fun persistProgressIfChanged() {
        val stateStore = store ?: return
        val progress = ReaderProgress(currentChapterIndex, currentPageIndex)
        if (progress == lastSavedProgress) return
        lastSavedProgress = progress
        scope.launch { withContext(NonCancellable) { runCatching { stateStore.saveProgress(bookId, progress) } } }
    }

    private companion object {
        /** 预取时单侧最多预取的章节数（与字数上限共同生效）。 */
        const val PREFETCH_MAX_CHAPTERS_PER_SIDE = 3
        /** 预取窗口累计正文长度上限（不含当前章），超过后另一侧只保留至少 1 章。 */
        const val PREFETCH_MAX_CHARS = 30_000
        /** 内存中保留分页结果的章节数上限（LRU，超出后淘汰最久未读的章节分页，正文保留）。 */
        const val MAX_CACHED_CHAPTERS = 16
    }
}
