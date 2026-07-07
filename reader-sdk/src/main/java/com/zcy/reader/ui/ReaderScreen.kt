package com.zcy.reader.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zcy.reader.config.ReadingMode
import com.zcy.reader.engine.dpToPx
import com.zcy.reader.model.Chapter
import com.zcy.reader.model.ChapterContentLoader
import com.zcy.reader.state.ChapterHolder
import com.zcy.reader.state.LocalReaderConfig
import com.zcy.reader.state.LocalReaderPaint
import com.zcy.reader.state.ReaderViewModel
import com.zcy.reader.ui.page.PageWithGesture
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior

// ── 主入口 ──

@Composable
fun ReaderScreen(
    chapters: List<Chapter>,
    chapterLoader: ChapterContentLoader,
    modifier: Modifier = Modifier,
) {
    val viewModel: ReaderViewModel = viewModel()
    viewModel.initChapters(chapters, chapterLoader)
    NewReaderTheme(viewModel.config) {
        Box(modifier = modifier) {
            ReaderContent(chapters, viewModel)

            if (viewModel.settingState()) {
                ReaderSettingsPanel()
            }
        }
    }
}

// ── 渲染调度 ──

@Composable
private fun ReaderContent(
    chapters: List<Chapter>,
    viewModel: ReaderViewModel,
) {
    viewModel.setLayoutParams(
        textConfig = LocalReaderConfig.current.textConfig,
        paint = LocalReaderPaint.current,
        screenHeightPx = LocalConfiguration.current.screenHeightDp.dpToPx(),
    )

    if (LocalReaderConfig.current.readingMode == ReadingMode.VERTICAL_SCROLL) {
        VerticalChapterReader(chapters)
    } else {
        HorizontalPageReader(chapters)
    }
}

// ════════════════════════════════════════════
// 竖滑模式：所有章节标题始终可见，内容按需加载
// ════════════════════════════════════════════

/**
 * 计算第 [targetCi] 章第一篇 item 所在的 LazyColumn/LazyRow 位置。
 * 每章贡献：未加载 = 1 个 placeholder，已加载 = 实际 pageCount 个 item。
 */
private fun chapterFirstItemIndex(targetCi: Int, holders: List<ChapterHolder>): Int {
    var index = 0
    for (ci in 0 until targetCi) {
        val holder = holders[ci]
        val coerceAtLeast = holder.pages.size.coerceAtLeast(1)
        index += coerceAtLeast
        if (coerceAtLeast > 1) {
            println("chapterFirstItemIndex cid:${holder.chapter.id} : ${holder.pages.size}")
        }
    }
    return index
}

/** 反向映射：item 索引 → 所属的章节索引 */
private fun chapterIndexAtItemIndex(itemIndex: Int, holders: List<ChapterHolder>): Int {
    var accumulated = 0
    for (ci in holders.indices) {
        val itemCount = holders[ci].pages.size.coerceAtLeast(1)
        if (itemIndex < accumulated + itemCount) return ci
        accumulated += itemCount
    }
    return holders.lastIndex
}

@Composable
private fun VerticalChapterReader(
    chapters: List<Chapter>,
) {
    val viewModel: ReaderViewModel = viewModel()
    val listState = rememberLazyListState()
    val seekTarget = viewModel.seekToIndex

    // Seek 桥梁：seekToIndex 变化时更新滚动目标

    println("VerticalChapterReader recompose ")
    LaunchedEffect(seekTarget) {
        if (seekTarget in chapters.indices) {
            println("Seek 桥梁：seekToIndex 变化时更新滚动目标 $seekTarget")
            viewModel.currentChapterTitle = chapters[seekTarget].title
            listState.scrollToItem(chapterFirstItemIndex(seekTarget, viewModel.chapterHolders))
        }
    }

    // ② 加载（唯一触发源）—— 可见章节变化时自动触发
    LaunchedEffect(Unit) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .map { itemIdx -> chapterIndexAtItemIndex(itemIdx, viewModel.chapterHolders) }
            .distinctUntilChanged()
            .collectLatest { chapterIdx ->
                println("⌲ VerticalChapterReader: load chapter[$chapterIdx]")
                viewModel.currentChapterTitle = chapters[chapterIdx].title
                viewModel.loadChapterNeighborhood(cid = chapterIdx)
            }
    }

    LazyColumn(state = listState, modifier = Modifier.fillMaxWidth()) {
        for (ci in chapters.indices) {
            val holder = viewModel.chapterHolders[ci]

            val pages = holder.pages
            if (pages.isNotEmpty()) {
                println("  chapter[$ci]: ${pages.size} pages")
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
                    val screenHeightDp = LocalConfiguration.current.screenHeightDp + 120
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(screenHeightDp.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = holder.chapter.title,
                            style = MaterialTheme.typography.headlineLarge,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HorizontalPageReader(
    chapters: List<Chapter>,
) {
    val viewModel: ReaderViewModel = viewModel()
    val listState = rememberLazyListState()
    val snapBehavior = rememberSnapFlingBehavior(listState)
    val seekTarget = viewModel.seekToIndex

    // Seek 桥梁：seekToIndex 变化时更新滚动目标

    println("HorizontalPageReader recompose ")
    LaunchedEffect(seekTarget) {
        if (seekTarget in chapters.indices) {
            println("Seek 桥梁：seekToIndex 变化时更新滚动目标 $seekTarget")
            viewModel.currentChapterTitle = chapters[seekTarget].title
            listState.scrollToItem(chapterFirstItemIndex(seekTarget, viewModel.chapterHolders))
        }
    }

    // ② 加载（唯一触发源）—— 可见章节变化时自动触发
    LaunchedEffect(Unit) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .map { itemIdx -> chapterIndexAtItemIndex(itemIdx, viewModel.chapterHolders) }
            .distinctUntilChanged()
            .collectLatest { chapterIdx ->
                println("⌲ HorizontalPageReader: load chapter[$chapterIdx]")
                viewModel.currentChapterTitle = chapters[chapterIdx].title
                viewModel.loadChapterNeighborhood(cid = chapterIdx)
            }
    }

    LazyRow(
        state = listState,
        flingBehavior = snapBehavior,
        modifier = Modifier.fillMaxSize(),
    ) {
        for (ci in chapters.indices) {
            val holder = viewModel.chapterHolders[ci]

            val pages = holder.pages
            if (pages.isNotEmpty()) {
                println("  chapter[$ci]: ${pages.size} pages")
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
                    val screenHeightDp = LocalConfiguration.current.screenHeightDp + 120
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(screenHeightDp.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = holder.chapter.title,
                            style = MaterialTheme.typography.headlineLarge,
                        )
                    }
                }
            }
        }
    }
}

