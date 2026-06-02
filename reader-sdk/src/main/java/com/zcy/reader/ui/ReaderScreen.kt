package com.zcy.reader.ui

import android.text.TextPaint
import android.view.WindowManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.getSystemService
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zcy.reader.config.ReaderTextConfig
import com.zcy.reader.config.ReadingMode
import com.zcy.reader.engine.PageInfo
import com.zcy.reader.engine.PageSplitEngine
import com.zcy.reader.engine.dpToPx
import com.zcy.reader.engine.screenHeight
import com.zcy.reader.engine.screenPair
import com.zcy.reader.model.Chapter
import com.zcy.reader.model.ChapterContentLoader
import com.zcy.reader.model.TextLine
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
    LazyColumn {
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
    var textLines by remember { mutableStateOf<List<TextLine>?>(null) }

    LaunchedEffect(key, textConfig) {
        textLines = viewModel.getOrLoadTextLines(key, textConfig, paint)
    }

    if (textLines != null) {
        PageWithGesture(textLines = textLines!!)
    } else {
        val current = LocalConfiguration.current
        val screenHeightDp = current.screenHeightDp + 120
        // 占位稍超一屏，避免第 2 章也被拉进视口
        val windowManager  = LocalContext.current.getSystemService<WindowManager>()
        println("screenHeightDp=$screenHeightDp ${current.densityDpi} screenPair:${windowManager?.screenPair} screenHeight:$screenHeight")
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

    // 加载指定章节 → 从 ViewModel 取排版 → 分页 → 追加到 allPages
    LaunchedEffect(chapterToLoad.intValue) {
        val idx = chapterToLoad.intValue
        if (idx < 0 || idx >= chapters.size) return@LaunchedEffect

        println("▶ 横滑加载 idx=$idx")
        try {
            val chapterId = chapters[idx].id
            val lines = viewModel.getOrLoadTextLines(chapterId, textConfig, textPaint)
            val pages = PageSplitEngine.splitToPages(lines, screenHeightPx, 40, 40)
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
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopStart
        ) {
            PageWithGesture(textLines = pageInfo.lines)
        }
    }
}
