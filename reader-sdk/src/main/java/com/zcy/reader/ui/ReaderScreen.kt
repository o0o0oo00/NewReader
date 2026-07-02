package com.zcy.reader.ui

import android.text.TextPaint
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zcy.reader.config.ReaderTextConfig
import com.zcy.reader.config.ReadingMode
import com.zcy.reader.engine.PageInfo
import com.zcy.reader.engine.PageSplitEngine
import com.zcy.reader.engine.dpToPx
import com.zcy.reader.model.Chapter
import com.zcy.reader.model.ChapterContentLoader
import com.zcy.reader.state.LocalReaderConfig
import com.zcy.reader.state.LocalReaderPaint
import com.zcy.reader.state.ReaderViewModel
import com.zcy.reader.ui.page.PageWithGesture
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

// ── 主入口 ──

@Composable
fun ReaderScreen(
    chapters: List<Chapter>,
    chapterLoader: ChapterContentLoader,
    modifier: Modifier = Modifier,
) {
    val viewModel: ReaderViewModel = viewModel()

    LaunchedEffect(chapters, chapterLoader) {
        viewModel.initChapters(chapters, chapterLoader)
    }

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
// 竖滑模式：VerticalPager 懒加载所有章节
// ════════════════════════════════════════════

@Composable
private fun VerticalChapterReader(
    chapters: List<Chapter>,
) {
    val viewModel: ReaderViewModel = viewModel()
    val config = LocalReaderConfig.current
    val paint = LocalReaderPaint.current
    val textConfig = config.textConfig
    val listState = rememberLazyListState()

    // 跟随 SeekBar 跳转章节，并预热上下章
    LaunchedEffect(viewModel.currentChapterIndex) {
        println("跳转章节 ${viewModel.currentChapterIndex}")
        val idx = viewModel.currentChapterIndex
        listState.scrollToItem(idx)
        // 预热上一章和下一章到缓存，滑动时不跳动
        launch { if (idx > 0) viewModel.getOrLoadTextLines(chapters[idx - 1].id, textConfig, paint) }
        launch { if (idx < chapters.lastIndex) viewModel.getOrLoadTextLines(chapters[idx + 1].id, textConfig, paint) }
    }

    LazyColumn(state = listState, modifier = Modifier.fillMaxWidth()
        ) {
        itemsIndexed(
            items = chapters,
            key = { _, chapter -> chapter.id }
        ) { index, chapter ->
            ChapterContent(
                key = chapter.id,
                title = chapter.title,
                viewModel = viewModel,
                textConfig = textConfig,
                paint = paint,
            )
        }
    }
}

@Composable
private fun ChapterContent(
    key: String,
    title: String,
    viewModel: ReaderViewModel,
    textConfig: ReaderTextConfig,
    paint: TextPaint,
) {
    // 初始值从缓存直接取，避免先占位再切换导致跳动
    var textLines by remember { mutableStateOf(viewModel.getCachedTextLines(key)) }

    LaunchedEffect(key, textConfig) {
        textLines = viewModel.getOrLoadTextLines(key, textConfig, paint)
    }

    Column(modifier = Modifier.fillMaxWidth().wrapContentHeight()) {
        // 章节标题
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(start = 12.dp, top = 16.dp, bottom = 8.dp)
        )

        if (!textLines.isNullOrEmpty()) {
            PageWithGesture(textLines = textLines!!)
        } else {
            val screenHeightDp = LocalConfiguration.current.screenHeightDp + 120
            // 占位稍超一屏，避免第 2 章也被拉进视口
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(screenHeightDp.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineLarge,
                )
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
            val chapterId = chapters[idx].id
            val lines = viewModel.getOrLoadTextLines(chapterId, textConfig, textPaint)
            val titleHeightPx = 60.dpToPx()  // 标题预留高度
            val pages = PageSplitEngine.splitToPages(lines, screenHeightPx, 40, 40, titleHeightPx)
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
