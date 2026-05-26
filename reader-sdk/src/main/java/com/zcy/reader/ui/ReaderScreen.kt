package com.zcy.reader.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.zcy.reader.model.BookChapter
import com.zcy.reader.model.TextLine
import com.zcy.reader.state.LocalReaderConfig
import com.zcy.reader.state.LocalReaderPaint
import com.zcy.reader.state.ReaderViewModel

@Composable
fun NewReader(chapter: BookChapter) {
    val viewModel: ReaderViewModel = viewModel()
    val config = viewModel.config
    NewReaderTheme(config) {
        ReaderScreen(
            chapter = chapter,
            modifier = Modifier.fillMaxSize(),
        ) {
            viewModel.updateConfig(it)
        }
    }
}

@Composable
private fun ReaderScreen(
    chapter: BookChapter,
    modifier: Modifier = Modifier,
    onConfigChange: (ReaderConfig) -> Unit,
) {

    val config = LocalReaderConfig.current
    println("ReaderScreen updateConfig $config")

    if (config.readingMode == ReadingMode.VERTICAL_SCROLL) {
        VerticalScrollReader(
            chapter = chapter,
            onTap = {}
        )
    } else {
        HorizontalPageReader(
            modifier = modifier,
            chapter = chapter,
        )
    }
}

@Composable
private fun VerticalScrollReader(
    chapter: BookChapter?,
    onTap: () -> Unit
) {
    println("recompose VerticalScrollReader")
    ReaderContent(
        chapter = chapter,
        modifier = Modifier.padding(top = 8.dp),
        onTap = onTap,
        onDoubleTap = {

        },
    )
}

@Composable
private fun HorizontalPageReader(
    modifier: Modifier = Modifier,
    chapter: BookChapter?,
) {
    var showSettings by remember { mutableStateOf(false) }
    val current = LocalReaderConfig.current
    val textPaint = LocalReaderPaint.current
    val textConfig = current.textConfig
    val allLines = remember(chapter, textConfig) {
        chapter?.let {
            createTextLines(
                it.content.split("\n").map { line -> line.trim() },
                textConfig,
                textPaint
            )
        } ?: emptyList()
    }
    val screenHeightPx = LocalConfiguration.current.screenHeightDp.dpToPx()

    val pageInfos = remember(allLines) {
        PageSplitEngine.splitToPages(
            allLines = allLines,
            screenHeightPx = screenHeightPx,
            topPadding = 40,
            bottomPadding = 40,
        )
    }

    val pagerState = rememberPagerState(pageCount = { pageInfos.size })
    HorizontalPager(
        state = pagerState,
        modifier = Modifier
            .fillMaxWidth()
            .height(screenHeightPx.dp),
    ) { page ->
        val pageInfo = pageInfos.getOrNull(page) ?: return@HorizontalPager
        PageContent(
            lines = pageInfo.lines,
            onTap = { showSettings = !showSettings },
        )
    }
}

@Composable
private fun PageContent(
    lines: List<TextLine>,
    onTap: () -> Unit,
) {
    val paint = LocalReaderPaint.current

    Box(modifier = Modifier.fillMaxSize()) {
        lines.forEach { line ->
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawSingleTextLine(line, paint)
            }
        }
    }
}
