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
import kotlinx.coroutines.Job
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
    private var loadToken = 0L
    private var prepareToken = 0L
    private val holderLoadTokens = HashMap<Int, Long>()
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
        for (holder in holders) {
            holder.pages = emptyList()
            holder.loadState = ChapterLoadState.INIT
            holder.errorMessage = null
        }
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

    private suspend fun loadChapterPages(chapterIndex: Int, spec: ReaderLayoutSpec): List<PageInfo> {
        val holder = holders[chapterIndex]
        if (holder.loadState == ChapterLoadState.DONE && holder.pages.isNotEmpty()) {
            return holder.pages
        }
        val token = ++loadToken
        holderLoadTokens[chapterIndex] = token
        holder.loadState = ChapterLoadState.LOADING
        holder.errorMessage = null
        try {
            val content: ChapterContent = holder.content ?: loader.load(holder.chapter.id).also { loaded ->
                if (holderLoadTokens[chapterIndex] != token) return emptyList()
                holder.content = loaded
            }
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
            if (holderLoadTokens[chapterIndex] != token) return emptyList()
            if (pages.isEmpty()) {
                holder.pages = emptyList()
                holder.loadState = ChapterLoadState.ERROR
                holder.errorMessage = "章节内容为空"
                return emptyList()
            }
            holder.pages = pages
            holder.loadState = ChapterLoadState.DONE
            return pages
        } catch (e: CancellationException) {
            if (holderLoadTokens[chapterIndex] == token) {
                holder.loadState = ChapterLoadState.INIT
            }
            throw e
        } catch (e: Exception) {
            if (holderLoadTokens[chapterIndex] == token) {
                holder.pages = emptyList()
                holder.loadState = ChapterLoadState.ERROR
                holder.errorMessage = e.message?.takeIf { it.isNotBlank() } ?: "加载失败"
            }
            return emptyList()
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
            for (neighbor in intArrayOf(chapterIndex - 1, chapterIndex + 1)) {
                if (neighbor !in chapters.indices) continue
                val holder = holders[neighbor]
                if (holder.loadState == ChapterLoadState.INIT || holder.loadState == ChapterLoadState.ERROR) {
                    loadChapterPages(neighbor, spec)
                }
            }
        }
    }

    fun updateConfig(newConfig: ReaderConfig) {
        val old = config
        if (old == newConfig) return
        config = newConfig
        store?.let { stateStore ->
            scope.launch { runCatching { stateStore.saveSettings(newConfig) } }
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
            scope.launch { runCatching { stateStore.saveBookmarks(bookId, updated) } }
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
        scope.launch { runCatching { stateStore.saveProgress(bookId, progress) } }
    }
}
