package com.zcy.reader.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import android.app.Activity
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zcy.reader.config.ReadingMode
import com.zcy.reader.engine.dpToPx
import com.zcy.reader.model.Chapter
import com.zcy.reader.model.ChapterContentLoader
import com.zcy.reader.state.ChapterHolder
import com.zcy.reader.state.ChapterLoadState
import com.zcy.reader.state.LocalReaderConfig
import com.zcy.reader.state.LocalReaderPaint
import com.zcy.reader.state.ReaderViewModel
import com.zcy.reader.template.ReaderTocSheet
import com.zcy.reader.ui.page.PageWithGesture
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.ui.unit.sp

private const val PROGRESS_BAR_HEIGHT = 3

@Composable
fun ReaderScreen(
    chapters: List<Chapter>,
    chapterLoader: ChapterContentLoader,
    modifier: Modifier = Modifier,
) {
    val viewModel: ReaderViewModel = viewModel()
    viewModel.initChapters(chapters, chapterLoader)

    val context = LocalContext.current
    LaunchedEffect(Unit) {
        (context as? Activity)?.window?.let { viewModel.attachWindow(it) }
    }

    LaunchedEffect(Unit) {
        viewModel.restoreState(chapters.size)
        val (ci, ii) = viewModel.readerPrefs.loadPosition()
        if (ci in chapters.indices) {
            viewModel.onChapterChanged(ci, ii)
            viewModel.switchChapter(ci)
        }
    }

    NewReaderTheme(viewModel.config) {
        Box(modifier = modifier) {
            ReaderContent(chapters, viewModel)

            if (viewModel.settingState()) {
                ReaderSettingsPanel()
            }

            if (viewModel.showToc) {
                ReaderTocSheet(
                    chapters = chapters,
                    currentChapterIndex = viewModel.currentChapterIndex,
                    onChapterSelected = { viewModel.switchChapter(it) },
                    onDismiss = { viewModel.toggleToc() },
                )
            }
        }
    }
}

@Composable
private fun ReaderContent(
    chapters: List<Chapter>,
    viewModel: ReaderViewModel,
) {
    val cfg = LocalReaderConfig.current
    viewModel.setLayoutParams(
        textConfig = cfg.textConfig,
        paint = LocalReaderPaint.current,
        screenHeightPx = LocalConfiguration.current.screenHeightDp.dpToPx(),
        topPaddingPx = cfg.topFixedPaddingDp.dpToPx(),
        bottomPaddingPx = cfg.bottomAdPaddingDp.dpToPx(),
    )

    val content = @Composable {
        if (cfg.readingMode == ReadingMode.VERTICAL_SCROLL) {
            VerticalChapterReader(chapters)
        } else {
            HorizontalPageReader(chapters)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        content()
        if (cfg.showProgress && chapters.isNotEmpty()) {
            val fraction = (viewModel.currentChapterIndex + 1).toFloat() / chapters.size

            // 页码显示
            val pageNum = viewModel.currentPageNumber
            val total = viewModel.totalPages
            if (total > 0) {
                Text(
                    text = "第 $pageNum/$total 页",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 12.dp, bottom = (PROGRESS_BAR_HEIGHT + 6).dp),
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .height(PROGRESS_BAR_HEIGHT.dp)
                    .align(Alignment.BottomCenter)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
    }
}

// ════════════════════════════════════════════

private fun chapterFirstItemIndex(targetCi: Int, holders: List<ChapterHolder>): Int {
    var index = 0
    for (ci in 0 until targetCi) {
        index += holders[ci].pages.size.coerceAtLeast(1)
    }
    return index
}

private fun chapterIndexAtItemIndex(itemIndex: Int, holders: List<ChapterHolder>): Int {
    var accumulated = 0
    for (ci in holders.indices) {
        val itemCount = holders[ci].pages.size.coerceAtLeast(1)
        if (itemIndex < accumulated + itemCount) return ci
        accumulated += itemCount
    }
    return holders.lastIndex
}

// ── 页码计算 ──

/**
 * 根据 LazyList item 索引计算当前全局页码（1-based）。
 * item 索引 → 所属章节 → 该章节内页序号 + 前面所有章节已加载页数。
 */
private fun currentPageFromItemIndex(itemIndex: Int, holders: List<ChapterHolder>): Int {
    var accumulated = 0
    for (ci in holders.indices) {
        val pageCount = holders[ci].pages.size.coerceAtLeast(1)
        if (itemIndex < accumulated + pageCount) {
            val pageInChapter = (itemIndex - accumulated).coerceIn(
                0, (holders[ci].pages.size - 1).coerceAtLeast(0)
            )
            return accumulated + pageInChapter + 1
        }
        accumulated += pageCount
    }
    return accumulated.coerceAtLeast(1)
}

/** 所有已加载章节的总页数 */
private fun totalLoadedPages(holders: List<ChapterHolder>): Int {
    var total = 0
    for (holder in holders) {
        total += holder.pages.size.coerceAtLeast(1)
    }
    return total
}

@Composable
private fun VerticalChapterReader(chapters: List<Chapter>) {
    val viewModel: ReaderViewModel = viewModel()
    val listState = rememberLazyListState()
    val seekTarget = viewModel.seekToIndex

    LaunchedEffect(seekTarget) {
        if (seekTarget in chapters.indices) {
            listState.scrollToItem(chapterFirstItemIndex(seekTarget, viewModel.chapterHolders))
        }
    }

    LaunchedEffect(Unit) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .map { it to chapterIndexAtItemIndex(it, viewModel.chapterHolders) }
            .distinctUntilChanged()
            .collectLatest { (itemIdx, chapterIdx) ->
                viewModel.currentChapterTitle = chapters[chapterIdx].title
                viewModel.onChapterChanged(chapterIdx, itemIdx)
                viewModel.loadChapterNeighborhood(cid = chapterIdx)
            }
    }

    // 页码追踪
    LaunchedEffect(Unit) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .collectLatest { itemIdx ->
                viewModel.currentPageNumber = currentPageFromItemIndex(itemIdx, viewModel.chapterHolders)
                viewModel.totalPages = totalLoadedPages(viewModel.chapterHolders)
            }
    }

    LazyColumn(state = listState, modifier = Modifier.fillMaxWidth()) {
        for (ci in chapters.indices) {
            renderChapter(ci, viewModel.chapterHolders[ci])
        }
    }
}

@Composable
private fun HorizontalPageReader(chapters: List<Chapter>) {
    val viewModel: ReaderViewModel = viewModel()
    val listState = rememberLazyListState()
    val snapBehavior = rememberSnapFlingBehavior(listState)
    val seekTarget = viewModel.seekToIndex

    LaunchedEffect(seekTarget) {
        if (seekTarget in chapters.indices) {
            listState.scrollToItem(chapterFirstItemIndex(seekTarget, viewModel.chapterHolders))
        }
    }

    LaunchedEffect(Unit) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .map { it to chapterIndexAtItemIndex(it, viewModel.chapterHolders) }
            .distinctUntilChanged()
            .collectLatest { (itemIdx, chapterIdx) ->
                viewModel.currentChapterTitle = chapters[chapterIdx].title
                viewModel.onChapterChanged(chapterIdx, itemIdx)
                viewModel.loadChapterNeighborhood(cid = chapterIdx)
            }
    }

    // 页码追踪
    LaunchedEffect(Unit) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .collectLatest { itemIdx ->
                viewModel.currentPageNumber = currentPageFromItemIndex(itemIdx, viewModel.chapterHolders)
                viewModel.totalPages = totalLoadedPages(viewModel.chapterHolders)
            }
    }

    LazyRow(state = listState, flingBehavior = snapBehavior, modifier = Modifier.fillMaxSize()) {
        for (ci in chapters.indices) {
            renderChapter(ci, viewModel.chapterHolders[ci])
        }
    }
}

// ════════════════════════════════════════════

private fun LazyListScope.renderChapter(ci: Int, holder: ChapterHolder) {
    val pages = holder.pages
    if (pages.isNotEmpty()) {
        pages.forEachIndexed { pageIdx, pageInfo ->
            item(key = "page_${holder.chapter.id}_$pageIdx") {
                PageWithGesture(
                    chapterTitle = if (pageIdx == 0) holder.chapter.title else null,
                    textLines = pageInfo.lines,
                )
            }
        }
    } else {
        item(key = "loading_${holder.chapter.id}") {
            ChapterPlaceholder(holder)
        }
    }
}

@Composable
private fun ChapterPlaceholder(holder: ChapterHolder) {
    val screenHeightDp = LocalConfiguration.current.screenHeightDp + 120
    Box(
        modifier = Modifier.fillMaxWidth().height(screenHeightDp.dp),
        contentAlignment = Alignment.Center,
    ) {
        when (holder.loadState) {
            ChapterLoadState.ERROR -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = holder.errorMessage ?: "加载失败",
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(16.dp),
                    )
                    Button(
                        onClick = {
                            // 重置状态为 INIT 以便下次 snapshotFlow 触发重新加载
                            holder.loadState = ChapterLoadState.INIT
                            holder.errorMessage = null
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                        ),
                    ) {
                        Text("重试")
                    }
                }
            }
            else -> Text(
                text = holder.chapter.title,
                style = MaterialTheme.typography.headlineLarge,
            )
        }
    }
}
