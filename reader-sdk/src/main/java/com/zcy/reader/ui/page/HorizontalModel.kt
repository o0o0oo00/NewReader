package com.zcy.reader.ui.page
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zcy.reader.model.Chapter
import com.zcy.reader.state.ChapterHolder
import com.zcy.reader.state.ReaderViewModel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged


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
            PageWithGesture(
                chapterTitle = if (chapterStart == page) chapters[chapterIdx].title else null,
                textLines = pageInfo.lines,
            )
        }
    }
}
