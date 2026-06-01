package com.zcy.reader.ui

import android.text.TextPaint
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zcy.reader.config.ReaderConfig
import com.zcy.reader.config.ReadingMode
import com.zcy.reader.engine.PageSplitEngine
import com.zcy.reader.engine.createTextLines
import com.zcy.reader.engine.dpToPx
import com.zcy.reader.engine.splitChapter
import com.zcy.reader.model.BookChapter
import com.zcy.reader.model.ChapterContentLoader
import com.zcy.reader.model.ChapterMeta
import com.zcy.reader.model.TextLine
import com.zcy.reader.model.toMeta
import com.zcy.reader.state.LocalReaderConfig
import com.zcy.reader.state.LocalReaderPaint
import com.zcy.reader.state.ReaderViewModel
import com.zcy.reader.ui.page.PageWithGesture

// ── 主入口 ──

@Composable
fun ReaderScreen(
    chapters: List<ChapterMeta>,
    chapterLoader: ChapterContentLoader,
    modifier: Modifier = Modifier,
) {
    val viewModel: ReaderViewModel = viewModel()

    NewReaderTheme(viewModel.config) {
        Box(modifier = modifier) {
            ReaderContent(chapters, chapterLoader)

            if (viewModel.settingState()) {
                ReaderSettingsPanel()
            }
        }
    }
}

// ── 渲染调度 ──

@Composable
private fun ReaderContent(
    chapters: List<ChapterMeta>,
    chapterLoader: ChapterContentLoader,
) {
    val config = LocalReaderConfig.current

    if (config.readingMode == ReadingMode.VERTICAL_SCROLL) {
        VerticalChapterReader(chapters, chapterLoader)
    } else {
        MergedPageReader(chapters, chapterLoader)
    }
}

// ════════════════════════════════════════════
// 竖滑模式：VerticalPager 懒加载所有章节
// ════════════════════════════════════════════

@Composable
private fun VerticalChapterReader(
    chapters: List<ChapterMeta>,
    chapterLoader: ChapterContentLoader,
) {
    val config = LocalReaderConfig.current
    val paint = LocalReaderPaint.current
    val contentCache = remember { mutableMapOf<Int, List<TextLine>>() }

    LazyColumn {
        itemsIndexed(chapters) { index, chapter ->
            // item key = chapter.id，避免位置变化导致重新加载
            ChapterContent(
                key = chapter.id,
                index = index,
                chapterLoader = chapterLoader,
                contentCache = contentCache,
                config = config,
                paint = paint,
            )
        }
    }
}

@Composable
private fun ChapterContent(
    key: String,
    index: Int,
    chapterLoader: ChapterContentLoader,
    contentCache: MutableMap<Int, List<TextLine>>,
    config: ReaderConfig,
    paint: TextPaint,
) {
    var content by remember(key) { mutableStateOf<List<TextLine>>(listOf()) }
    LaunchedEffect(key) {
        val lines = contentCache[index]
        lines?.let { content = it; return@LaunchedEffect }
        println("key:$key, index:$index, lines:$lines")
        try {
            val text = chapterLoader.load(key)
            val createTextLines = createTextLines(text.splitChapter(), config.textConfig, paint)
            contentCache[index] = createTextLines
            content = createTextLines
        } catch (_: Exception) { }
    }

    PageWithGesture(textLines = content)
}

// ════════════════════════════════════════════
// 横滑模式：合并分页，动态增长
// ════════════════════════════════════════════

@Composable
private fun MergedPageReader(
    chapters: List<ChapterMeta>,
    chapterLoader: ChapterContentLoader,
) {
    val config = LocalReaderConfig.current
    val textPaint = LocalReaderPaint.current
    val textConfig = config.textConfig
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val screenHeightPx = screenHeightDp.dpToPx()

    val contentCache = remember { mutableMapOf<Int, String>() }
    val allPages = remember { mutableStateListOf<com.zcy.reader.engine.PageInfo>() }
    val loadedUpTo = remember { mutableIntStateOf(-1) }
    val chapterToLoad = remember { mutableIntStateOf(0) }

    // 加载指定章节 → 排版 → 分页 → 追加到 allPages
    LaunchedEffect(chapterToLoad.intValue) {
        val idx = chapterToLoad.intValue
        if (idx < 0 || idx >= chapters.size) return@LaunchedEffect
        if (contentCache.containsKey(idx)) return@LaunchedEffect

        try {
            val meta = chapters[idx]
            val content = chapterLoader.load(meta.id)
            contentCache[idx] = content
            val lines = createTextLines(content.splitChapter(), textConfig, textPaint)
            val pages = PageSplitEngine.splitToPages(lines, screenHeightPx, 40, 40)
            allPages.addAll(pages)
            loadedUpTo.intValue = idx
        } catch (_: Exception) { }
    }

    // 初始加载第 0 章
    LaunchedEffect(Unit) { chapterToLoad.intValue = 0 }

    val pagerState = rememberPagerState(pageCount = { allPages.size })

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
    ) { page ->
        val pageInfo = allPages.getOrNull(page) ?: return@HorizontalPager
        PageWithGesture(textLines = pageInfo.lines)
    }
}

// ════════════════════════════════════════════
// 兼容旧版入口
// ════════════════════════════════════════════

@Composable
fun NewReader(chapter: BookChapter) {
    val viewModel: ReaderViewModel = viewModel()
    val meta = listOf(chapter.toMeta())
    val loader = object : ChapterContentLoader {
        override suspend fun load(chapterId: String): String = chapter.content
    }

    NewReaderTheme(viewModel.config) {
        Box(modifier = Modifier.fillMaxSize()) {
            ReaderContent(meta, loader)

            if (viewModel.settingState()) {
                ReaderSettingsPanel()
            }
        }
    }
}
