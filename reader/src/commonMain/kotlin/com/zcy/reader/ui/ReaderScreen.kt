package com.zcy.reader.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zcy.reader.cache.ChapterCache
import com.zcy.reader.config.ReaderConfig
import com.zcy.reader.config.ReadingMode
import com.zcy.reader.engine.rememberReaderTextMeasurer
import com.zcy.reader.event.ReaderEvent
import com.zcy.reader.model.Chapter
import com.zcy.reader.model.ChapterContentLoader
import com.zcy.reader.state.ChapterLoadState
import com.zcy.reader.state.ReaderLayoutSpec
import com.zcy.reader.state.ReaderState
import com.zcy.reader.state.ReaderStateStore
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.roundToInt

/**
 * 嵌入式阅读器入口。
 *
 * 宿主只需提供稳定的章节目录 [chapters]、按章懒加载的 [chapterLoader]，
 * 以及可选的持久化实现 [stateStore] 与正文本地缓存 [chapterCache]（如 JsonFileChapterCache）。
 * 提供 [chapterCache] 时优先读缓存、命中即不再调用 [chapterLoader]；缓存缺失或过期刷新时才请求。
 * 界面、手势、设置、目录、进度保存均由阅读器负责，
 * 宿主负责自己的窗口/Activity/导航与返回键处理。
 *
 * [chapters] 与 [chapterLoader] 在同一个 [bookId] 的阅读会话内应保持稳定（不会随重组变化）。
 */
@OptIn(ExperimentalComposeUiApi::class)
@Suppress("DEPRECATION")
@Composable
fun ReaderScreen(
    bookId: String,
    chapters: List<Chapter>,
    chapterLoader: ChapterContentLoader,
    modifier: Modifier = Modifier,
    stateStore: ReaderStateStore? = null,
    initialConfig: ReaderConfig = ReaderConfig(),
    onBack: (() -> Unit)? = null,
    onEvent: ((ReaderEvent) -> Unit)? = null,
    chapterCache: ChapterCache? = null,
) {
    val scope = rememberCoroutineScope()
    val state = remember(bookId) {
        ReaderState(
            bookId = bookId,
            chapters = chapters,
            loader = chapterLoader,
            store = stateStore,
            scope = scope,
            initialConfig = initialConfig,
            cache = chapterCache,
        )
    }
    SideEffect { state.onEvent = onEvent }
    LaunchedEffect(state) { state.restore() }
    val focusRequester = remember { FocusRequester() }
    val windowInfo = LocalWindowInfo.current
    LaunchedEffect(windowInfo.isWindowFocused) {
        if (windowInfo.isWindowFocused) {
            withFrameNanos { }
            runCatching { focusRequester.requestFocus() }
        }
    }

    BackHandler(enabled = state.hasOverlays) { state.closeOverlays() }

    NewReaderTheme(state.config.theme) {
        val density = LocalDensity.current
        val measurer = rememberReaderTextMeasurer()
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .onPreviewKeyEvent { event -> handleReaderKey(event, state) }
                .focusRequester(focusRequester)
                .focusable(),
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                val widthPx = with(density) { maxWidth.value * density.density }.toInt()
                val heightPx = with(density) { maxHeight.value * density.density }.toInt()
                val spec = remember(widthPx, heightPx, density, measurer) {
                    ReaderLayoutSpec(widthPx, heightPx, density, measurer)
                }
                LaunchedEffect(state, state.ready, spec) {
                    if (state.ready) state.onLayoutSpecChanged(spec)
                }
                ReaderBody(state = state, onBack = onBack)
            }
        }
    }
}

@Composable
private fun ReaderBody(state: ReaderState, onBack: (() -> Unit)?) {
    val config = state.config
    Box(modifier = Modifier.fillMaxSize()) {
        if (state.chapters.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "暂无章节",
                    color = MaterialTheme.colorScheme.onBackground,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        } else {
            ReaderPager(state)
        }

        if (config.brightness < 1f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = (1f - config.brightness) * 0.55f))
            )
        }

        if (config.showProgress && state.chapters.isNotEmpty() && !state.showBars) {
            ReaderProgressOverlay(
                state = state,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        AnimatedVisibility(
            visible = state.showBars,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            ReaderTopBar(
                title = state.currentChapter?.title.orEmpty(),
                onBack = onBack,
                bookmarked = state.isCurrentPageBookmarked,
                onBookmarkClick = state::toggleBookmark,
            )
        }

        AnimatedVisibility(
            visible = state.showBars,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            ReaderBottomBar(
                onToc = state::toggleToc,
                onBookmarks = state::toggleBookmarksSheet,
                onSettings = state::toggleSettings,
                onNightMode = state::toggleNightMode,
            )
        }

        if (state.showSettings) {
            ReaderSettingsPanel(state)
        }
        if (state.showToc) {
            ReaderTocSheet(state)
        }
        if (state.showBookmarks) {
            ReaderBookmarksSheet(state)
        }
    }
}

@Composable
private fun ReaderProgressOverlay(state: ReaderState, modifier: Modifier = Modifier) {
    val pageCount = state.currentPageCount
    val chapterCount = state.chapters.size
    val fraction = if (chapterCount == 0) {
        0f
    } else {
        val withinChapter = if (pageCount > 0) (state.currentPageIndex + 1).toFloat() / pageCount else 0f
        ((state.currentChapterIndex + withinChapter) / chapterCount).coerceIn(0f, 1f)
    }
    Box(modifier = modifier.fillMaxWidth()) {
        if (pageCount > 0) {
            Text(
                text = "第 ${state.currentPageIndex + 1}/$pageCount 页 · 全书 ${(fraction * 100).roundToInt()}%",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp),
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(fraction)
                .height(3.dp)
                .background(MaterialTheme.colorScheme.primary)
        )
    }
}

@Composable
private fun ReaderPager(state: ReaderState) {
    val horizontal = state.config.readingMode == ReadingMode.HORIZONTAL_PAGE
    val listState = rememberLazyListState()

    LaunchedEffect(state.seekRequest) {
        val request = state.seekRequest ?: return@LaunchedEffect
        val target = (boundaryOffset(request.chapterIndex) + request.pageIndex).coerceAtLeast(0)
        var completed = false
        try {
            if (request.animated) {
                listState.animateScrollToItem(target)
            } else {
                listState.scrollToItem(target)
            }
            completed = true
        } finally {
            if (completed) state.onSeekHandled(request) else state.onSeekCancelled(request)
        }
    }

    LaunchedEffect(listState, state) {
        snapshotFlow {
            val chapter = state.currentChapterIndex
            VisibleSnapshot(
                itemIndex = listState.firstVisibleItemIndex,
                scrolling = listState.isScrollInProgress,
                chapter = chapter,
                busy = state.isSeeking || state.isPreparing,
                pages = state.holders.getOrNull(chapter)?.pages?.size ?: 0,
                prevFailed = state.holders.getOrNull(chapter - 1)?.loadState == ChapterLoadState.ERROR,
                nextFailed = state.holders.getOrNull(chapter + 1)?.loadState == ChapterLoadState.ERROR,
            )
        }
            .distinctUntilChanged()
            .collect { snap ->
                if (snap.scrolling || snap.busy || snap.pages == 0) return@collect
                val rel = snap.itemIndex - boundaryOffset(snap.chapter)
                when {
                    rel < 0 -> if (snap.chapter > 0 && !snap.prevFailed) {
                        state.seekToChapter(snap.chapter - 1, Int.MAX_VALUE)
                    }
                    rel >= snap.pages -> if (
                        snap.chapter < state.chapters.lastIndex && !snap.nextFailed
                    ) {
                        state.seekToChapter(snap.chapter + 1, 0)
                    }
                    else -> state.onVisiblePageChanged(snap.chapter, rel)
                }
            }
    }

    if (horizontal) {
        val flingBehavior = rememberSnapFlingBehavior(listState)
        val wheelModifier = Modifier.pointerInput(state, horizontal) {
            var lastTurn = 0L
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    if (event.type != PointerEventType.Scroll) continue
                    val change = event.changes.firstOrNull() ?: continue
                    val delta = change.scrollDelta.y
                    if (delta == 0f) continue
                    event.changes.forEach { it.consume() }
                    val now = change.uptimeMillis
                    if (now - lastTurn < 180L) continue
                    lastTurn = now
                    if (delta > 0f) state.goToNextPage() else state.goToPreviousPage()
                }
            }
        }
        LazyRow(
            state = listState,
            flingBehavior = flingBehavior,
            modifier = Modifier.fillMaxSize().then(wheelModifier),
        ) {
            currentChapterItems(state)
        }
    } else {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
        ) {
            currentChapterItems(state)
        }
    }
}

private data class VisibleSnapshot(
    val itemIndex: Int,
    val scrolling: Boolean,
    val chapter: Int,
    val busy: Boolean,
    val pages: Int,
    val prevFailed: Boolean,
    val nextFailed: Boolean,
)

private fun boundaryOffset(chapterIndex: Int): Int = if (chapterIndex > 0) 1 else 0

private fun LazyListScope.currentChapterItems(state: ReaderState) {
    val chapterIndex = state.currentChapterIndex
    val holder = state.holders.getOrNull(chapterIndex) ?: return
    val chapter = holder.chapter
    if (chapterIndex > 0) {
        item(key = "prev_boundary_${chapter.id}") {
            ChapterBoundaryPage(
                state = state,
                targetChapterIndex = chapterIndex - 1,
                targetPage = Int.MAX_VALUE,
                title = "上一章：${state.chapters[chapterIndex - 1].title}",
                modifier = Modifier.fillParentMaxSize(),
            )
        }
    }
    val pages = holder.pages
    if (pages.isNotEmpty()) {
        pages.forEachIndexed { pageIndex, page ->
            item(key = "page_${chapter.id}_$pageIndex") {
                ReaderPageItem(
                    state = state,
                    page = page,
                    chapterTitle = if (pageIndex == 0) chapter.title else null,
                    modifier = Modifier.fillParentMaxSize(),
                )
            }
        }
    } else {
        item(key = "placeholder_${chapter.id}") {
            ChapterPlaceholder(
                state = state,
                chapterIndex = chapterIndex,
                modifier = Modifier.fillParentMaxSize(),
            )
        }
    }
    if (chapterIndex < state.chapters.lastIndex) {
        item(key = "next_boundary_${chapter.id}") {
            ChapterBoundaryPage(
                state = state,
                targetChapterIndex = chapterIndex + 1,
                targetPage = 0,
                title = "下一章：${state.chapters[chapterIndex + 1].title}",
                modifier = Modifier.fillParentMaxSize(),
            )
        }
    }
}

@Composable
private fun ChapterBoundaryPage(
    state: ReaderState,
    targetChapterIndex: Int,
    targetPage: Int,
    title: String,
    modifier: Modifier = Modifier,
) {
    val holder = state.holders.getOrNull(targetChapterIndex)
    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        if (holder?.loadState == ChapterLoadState.ERROR) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(24.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = holder.errorMessage ?: "加载失败",
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(12.dp))
                Button(onClick = { state.seekToChapter(targetChapterIndex, targetPage) }) {
                    Text("重试")
                }
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(16.dp))
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            }
        }
    }
}

@Composable
private fun ChapterPlaceholder(state: ReaderState, chapterIndex: Int, modifier: Modifier = Modifier) {
    val holder = state.holders[chapterIndex]
    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        if (holder.loadState == ChapterLoadState.ERROR) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(24.dp),
            ) {
                Text(
                    text = holder.chapter.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = holder.errorMessage ?: "加载失败",
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(12.dp))
                Button(onClick = { state.retryChapter(chapterIndex) }) {
                    Text("重试")
                }
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = holder.chapter.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(16.dp))
                CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
            }
        }
    }
}

private fun handleReaderKey(event: KeyEvent, state: ReaderState): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    if (state.showSettings || state.showToc || state.showBookmarks) return false
    return when (event.key) {
        Key.DirectionRight, Key.DirectionDown, Key.PageDown, Key.Spacebar,
        Key.NumPadDirectionRight, Key.NumPadDirectionDown, Key.NumPadPageDown -> {
            state.goToNextPage()
            true
        }
        Key.DirectionLeft, Key.DirectionUp, Key.PageUp,
        Key.NumPadDirectionLeft, Key.NumPadDirectionUp, Key.NumPadPageUp -> {
            state.goToPreviousPage()
            true
        }
        else -> false
    }
}
