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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zcy.reader.config.ReadingMode
import com.zcy.reader.engine.PageInfo
import com.zcy.reader.engine.dpToPx
import com.zcy.reader.model.Chapter
import com.zcy.reader.model.ChapterContentLoader
import com.zcy.reader.state.ChapterHolder
import com.zcy.reader.state.LocalReaderConfig
import com.zcy.reader.state.LocalReaderPaint
import com.zcy.reader.state.ReaderViewModel
import com.zcy.reader.ui.page.PageWithGesture
import kotlinx.coroutines.isActive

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
            ReaderContent(chapters)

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
) {
    val config = LocalReaderConfig.current

    if (config.readingMode == ReadingMode.VERTICAL_SCROLL) {
        VerticalChapterReader(chapters)
    } else {
        MergedPageReader(chapters)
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

@Composable
private fun VerticalChapterReader(
    chapters: List<Chapter>,
) {
    val viewModel: ReaderViewModel = viewModel()
    val paint = LocalReaderPaint.current
    val textConfig = LocalReaderConfig.current.textConfig
    val screenHeightPx = LocalConfiguration.current.screenHeightDp.dpToPx()
    val listState = rememberLazyListState()

    // 当前章节发生变化时：跳转到标题位置 → 加载分页
    LaunchedEffect(viewModel.currentChapterIndex, textConfig) {
        val cur = viewModel.currentChapterIndex
        if (cur !in chapters.indices) return@LaunchedEffect

        println("⌲ VerticalChapterReader: LaunchedEffect ci=$cur id=${chapters[cur].id}")

        // 1) 用当前 chapterHolders 算出正确位置（未加载时 pages.size=0 → coerceAtLeast(1)）再跳转
        val targetItem = chapterTitleItemIndex(cur, viewModel.chapterHolders)
        listState.scrollToItem(targetItem)
        println("  scrollToItem($targetItem) done")

        // 2) 加载排版并分页，holder.pages 更新后自动触发重组
        val pages = viewModel.getOrLoadPages(
            chapterId = chapters[cur].id,
            textConfig = textConfig,
            paint = paint,
            screenHeightPx = screenHeightPx,
        )
        println("  getOrLoadPages → ${pages.size} pages")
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

            // 内容区域：已加载则渲染页面，未加载则不渲染（只有标题）
            val pages = holder.pages
            if (pages.isNotEmpty()) {
                println("  chapter[$ci]: ${pages.size} pages")
                pages.forEachIndexed { pageIdx, pageInfo ->
                    item(key = "page_${holder.chapter.id}_$pageIdx") {
                        PageWithGesture(textLines = pageInfo.lines)
                    }
                }
            }
        }
    }
}

// ════════════════════════════════════════════
// 横滑模式：合并分页，动态增长
// ════════════════════════════════════════════

@Composable
private fun MergedPageReader(
    chapters: List<Chapter>,
) {
    val config = LocalReaderConfig.current
    val textPaint = LocalReaderPaint.current
    val textConfig = config.textConfig
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val screenHeightPx = screenHeightDp.dpToPx()

    val viewModel: ReaderViewModel = viewModel()
    val allPages = remember { mutableStateListOf<PageInfo>() }
    val loadedUpTo = remember { mutableIntStateOf(-1) }
    val chapterToLoad = remember { mutableIntStateOf(0) }
    // 记录每章的起始页索引（用于显示章标题）
    val chapterStartPages = remember { mutableListOf<Int>() }

    // 加载指定章节 → 从 ViewModel 取排版 → 分页 → 追加到 allPages
    LaunchedEffect(chapterToLoad.intValue) {
        val idx = chapterToLoad.intValue
        if (idx < 0 || idx >= chapters.size) return@LaunchedEffect

        println("▶ 横滑加载 idx=$idx")
        try {
            val chapter = chapters[idx]
            val pages = viewModel.getOrLoadPages(
                chapterId = chapter.id,
                textConfig = textConfig,
                paint = textPaint,
                screenHeightPx = screenHeightPx,
                topPadding = 40,
                bottomPadding = 40,
                firstPageTopPadding = 60.dpToPx(),  // 标题预留高度
            )
            chapterStartPages.add(allPages.size)  // 记录新章的起始页
            allPages.addAll(pages)
            loadedUpTo.intValue = idx
            println("✓ 横滑完成 idx=$idx pages=${pages.size}")
        } catch (e: Exception) {
            println("✕ 横滑异常 idx=$idx: ${e.message}")
        } finally {
            if (!isActive) {
                println("✕ 横滑取消 idx=$idx")
            } else {
                println("✕ 横滑结束 idx=$idx")
            }
        }
    }

    // 初始加载第 0 章
    LaunchedEffect(Unit) { chapterToLoad.intValue = 0 }

    val pagerState = rememberPagerState(pageCount = { allPages.size })

    // 跟随 SeekBar 跳转章节
    LaunchedEffect(viewModel.currentChapterIndex) {
        val targetPage = chapterStartPages.getOrNull(viewModel.currentChapterIndex)
        if (targetPage != null && targetPage != pagerState.currentPage) {
            pagerState.scrollToPage(targetPage)
        }
    }

    // 剩余 3 页时预加载下一章
    LaunchedEffect(pagerState.currentPage) {
        val currentLoaded = loadedUpTo.intValue
        if (currentLoaded >= 0 && allPages.size - pagerState.currentPage <= 3) {
            chapterToLoad.intValue = currentLoaded + 1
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
            // 判断当前页是不是某章的第一页
            val chapterIdx = chapterStartPages.indexOfLast { it <= page }
            val isFirstPage = chapterIdx >= 0 && chapterStartPages[chapterIdx] == page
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
