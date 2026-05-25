package com.zcy.reader.ui

import android.text.TextPaint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.zcy.reader.config.ReaderConfig
import com.zcy.reader.config.ReaderTextConfig
import com.zcy.reader.config.ReadingMode
import com.zcy.reader.engine.PageSplitEngine
import com.zcy.reader.engine.createTextLines
import com.zcy.reader.engine.spToPx
import com.zcy.reader.model.BookChapter
import com.zcy.reader.model.TextLine

/**
 * 阅读器统一入口 Composable
 *
 * @param config        所有用户设置项
 * @param chapters      章节列表（外部提供，网络/本地）
 * @param currentChapterIndex 当前阅读的章节索引
 * @param onConfigChange    设置变更回调
 * @param onChapterChange   章节切换回调
 * @param onProgressChanged 阅读进度变更回调（可选）
 */
@Composable
fun ReaderScreen(
    config: ReaderConfig,
    chapters: List<BookChapter>,
    currentChapterIndex: Int,
    onConfigChange: (ReaderConfig) -> Unit,
    onChapterChange: (Int) -> Unit,
    onProgressChanged: ((Float) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    // ── 排版计算 ──
    val currentChapter = chapters.getOrNull(currentChapterIndex)

    // ── 竖滑模式 ──
    if (config.readingMode == ReadingMode.VERTICAL_SCROLL) {
        VerticalScrollReader(
            chapter = currentChapter,
            config = config,
            modifier = modifier,
            onConfigChange = onConfigChange,
        )
    }
    // ── 横滑模式 ──
    else {
        HorizontalPageReader(
            chapter = currentChapter,
            config = config,
            modifier = modifier,
            onConfigChange = onConfigChange,
        )
    }
}

@Composable
private fun VerticalScrollReader(
    chapter: BookChapter?,
    config: ReaderConfig,
    modifier: Modifier,
    onConfigChange: (ReaderConfig) -> Unit,
) {
    var showSettings by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
        ) {
            ReaderContent(
                chapter = chapter,
                textConfig = config.textConfig,
                modifier = Modifier.padding(top = 8.dp),
                onTap = { showSettings = !showSettings },
                onDoubleTap = {
                    // TODO: 双击缩放
                },
            )
        }

        // 设置面板
        if (showSettings) {
            ReaderSettingsPanel(
                config = config,
                onConfigChange = onConfigChange,
                onDismiss = { showSettings = false }
            )
        }
    }
}

@Composable
private fun HorizontalPageReader(
    chapter: BookChapter?,
    config: ReaderConfig,
    modifier: Modifier,
    onConfigChange: (ReaderConfig) -> Unit,
) {
    var showSettings by remember { mutableStateOf(false) }
    val allLines = remember(chapter, config.textConfig) {
        chapter?.let {
            createTextLines(
                it.content.split("\n").map { line -> line.trim() },
                config.textConfig
            )
        } ?: emptyList()
    }
    val screenHeightPx = LocalConfiguration.current.screenHeightDp.dp
    val pageInfos = remember(allLines) {
        PageSplitEngine.splitToPages(
            allLines = allLines,
            screenHeightPx = 2000,
            topPadding = 40,
            bottomPadding = 40,
        )
    }
    var currentPage by remember { mutableIntStateOf(0) }

    Box(modifier = modifier.fillMaxSize()) {
        val page = pageInfos.getOrNull(currentPage) ?: return@Box

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            // Determine if we should flip page
                        },
                        onHorizontalDrag = { _, _ -> }
                    )
                }
        ) {
            PageContent(
                lines = page.lines,
                textConfig = config.textConfig,
                onTap = { showSettings = !showSettings },
            )
        }

        if (showSettings) {
            ReaderSettingsPanel(
                config = config,
                onConfigChange = onConfigChange,
                onDismiss = { showSettings = false }
            )
        }
    }
}

@Composable
private fun PageContent(
    lines: List<TextLine>,
    textConfig: ReaderTextConfig,
    onTap: () -> Unit,
) {
    val colorScheme = LocalColorScheme.current
    val paint = remember(textConfig) {
        TextPaint().apply {
            color = colorScheme.primary.toArgb()
            textSize = textConfig.fontSize.toFloat().spToPx()
            isAntiAlias = true
            isSubpixelText = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        lines.forEach { line ->
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawSingleTextLine(line, paint)
            }
        }
    }
}
