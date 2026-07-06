package com.zcy.reader.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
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
        HorizontalChapterReader(chapters)
    }
}

// ════════════════════════════════════════════
// 竖滑模式：所有章节标题始终可见，内容按需加载
// ════════════════════════════════════════════

/**
 * 计算第 [targetCi] 章标题所在的 LazyColumn item 位置。
 * 每章贡献：1（标题）+ pageCount（未加载 = 1，已加载 = 实际页数）个 item。
 */
private fun chapterTitleItemIndex(targetCi: Int, holders: List<ChapterHolder>): Int {
    var index = 0
    for (ci in 0 until targetCi) {
        index += 1                                              // 标题
        index += holders[ci].pages.size.coerceAtLeast(1)        // 内容（未加载=1，已加载=页数）
    }
    return index
}

/** 反向映射：LazyColumn item 索引 → 所属的章节索引 */
private fun chapterIndexAtItemIndex(itemIndex: Int, holders: List<ChapterHolder>): Int {
    var accumulated = 0
    for (ci in holders.indices) {
        val itemCount = 1 + holders[ci].pages.size.coerceAtLeast(1)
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
            listState.scrollToItem(chapterTitleItemIndex(seekTarget, viewModel.chapterHolders))
        }
    }

    // ② 加载（唯一触发源）—— 可见章节变化时自动触发
    LaunchedEffect(Unit) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .map { itemIdx -> chapterIndexAtItemIndex(itemIdx, viewModel.chapterHolders) }
            .distinctUntilChanged()
            .collectLatest { chapterIdx ->
                println("⌲ VerticalChapterReader: load chapter[$chapterIdx]")
                viewModel.loadChapterNeighborhood(cid = chapterIdx)
            }
    }

    LazyColumn(state = listState, modifier = Modifier.fillMaxWidth()) {
        for (ci in chapters.indices) {
            val holder = viewModel.chapterHolders[ci]

            // 章节标题：始终渲染，是 SeekBar 跳转的锚点
            item(key = "title_${holder.chapter.id}") {
                Text(
                    text = holder.chapter.title,
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.padding(start = 12.dp, top = 16.dp, bottom = 8.dp)
                )
            }

            // 内容区域：已加载则渲染页面，未加载则显示加载占位（纯渲染，不含加载逻辑）
            val pages = holder.pages
            if (pages.isNotEmpty()) {
                println("  chapter[$ci]: ${pages.size} pages")
                pages.forEachIndexed { pageIdx, pageInfo ->
                    item(key = "page_${holder.chapter.id}_$pageIdx") {
                        PageWithGesture(textLines = pageInfo.lines)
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

// ════════════════════════════════════════════
// 横滑模式：从 chapterHolders 派生扁平页
// ════════════════════════════════════════════

/** 反向映射：HorizontalPager page 索引 → 所属的章节索引（与 chapterIndexAtItemIndex 一致的思想） */
private fun chapterIndexAtPage(page: Int, holders: List<ChapterHolder>): Int {
    var accumulated = 0
    for (ci in holders.indices) {
        val pageCount = holders[ci].pages.size
        if (page < accumulated + pageCount) return ci
        accumulated += pageCount
    }
    return holders.lastIndex
}

/** 计算第 [targetCi] 章在 allPages 中的起始页索引 */
private fun chapterStartPage(targetCi: Int, holders: List<ChapterHolder>): Int {
    var page = 0
    for (ci in 0 until targetCi) {
        page += holders[ci].pages.size
    }
    return page
}

@Composable
private fun HorizontalChapterReader(
    chapters: List<Chapter>,
) {
    val viewModel: ReaderViewModel = viewModel()
    val screenHeightDp = LocalConfiguration.current.screenHeightDp

    // 从 chapterHolders 派生扁平页列表（响应式）
    val allPages by remember {
        derivedStateOf { viewModel.chapterHolders.flatMap { it.pages } }
    }

    val pagerState = rememberPagerState(pageCount = { allPages.size })

    // ① Seek 跳转：先加载确保页面存在，再滚动
    LaunchedEffect(viewModel.seekToIndex) {
        val target = viewModel.seekToIndex
        if (target !in chapters.indices) return@LaunchedEffect
        if (viewModel.chapterHolders[target].pages.isEmpty()) {
            viewModel.loadChapterNeighborhood(cid = target)
        }
        val targetPage = chapterStartPage(target, viewModel.chapterHolders)
        if (targetPage < allPages.size && targetPage != pagerState.currentPage) {
            pagerState.scrollToPage(targetPage)
        }
    }

    // ② 初始 + 预加载（唯一加载触发）：章节变化时自动加载
    LaunchedEffect(Unit) {
        viewModel.loadChapterNeighborhood(cid = 0)

        snapshotFlow {
            val cur = chapterIndexAtPage(pagerState.currentPage, viewModel.chapterHolders)
            (cur + 1).coerceAtMost(viewModel.chapterHolders.lastIndex)
        }
            .distinctUntilChanged()
            .collectLatest { chapterIdx ->
                if (chapterIdx in viewModel.chapterHolders.indices) {
                    viewModel.loadChapterNeighborhood(cid = chapterIdx)
                }
            }
    }

    HorizontalPager(
        state = pagerState,
        modifier = Modifier
            .fillMaxWidth()
            .height(screenHeightDp.dp),
        beyondViewportPageCount = 3,
    ) { page ->
        val pageInfo = allPages.getOrNull(page) ?: return@HorizontalPager
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopStart
        ) {
            val chapterIdx = chapterIndexAtPage(page, viewModel.chapterHolders)
            val chapterStart = chapterStartPage(chapterIdx, viewModel.chapterHolders)
            val isFirstPage = chapterStart == page
            if (isFirstPage) {
                Text(
                    text = chapters[chapterIdx].title,
                    style = MaterialTheme.typography.headlineLarge,
                    modifier = Modifier.padding(start = 16.dp, top = 24.dp)
                )
            }
            PageWithGesture(
                textLines = pageInfo.lines,
                modifier = if (isFirstPage) Modifier.padding(top = 60.dp) else Modifier
            )
        }
    }
}
