package com.zcy.reader.ui.page

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import com.zcy.reader.engine.PageSplitEngine
import com.zcy.reader.engine.createTextLines
import com.zcy.reader.engine.dpToPx
import com.zcy.reader.engine.splitChapter
import com.zcy.reader.model.BookChapter
import com.zcy.reader.state.LocalReaderConfig
import com.zcy.reader.state.LocalReaderPaint


@Composable
fun HorizontalPageReader(
    modifier: Modifier = Modifier,
    chapter: BookChapter?,
    onTap: () -> Unit = {},
) {
    var showSettings by remember { mutableStateOf(false) }
    val current = LocalReaderConfig.current
    val textPaint = LocalReaderPaint.current
    val textConfig = current.textConfig
    val allLines = remember(chapter, textConfig) {
        chapter?.let {
            createTextLines(
                it.content.splitChapter(),
                textConfig,
                textPaint
            )
        } ?: emptyList()
    }
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val screenHeightPx = screenHeightDp.dpToPx()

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
            .height(screenHeightDp.dp),
    ) { page ->
        val pageInfo = pageInfos.getOrNull(page) ?: return@HorizontalPager
        PageWithGesture(textLines = pageInfo.lines)
    }
}
