package com.zcy.reader.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zcy.reader.config.ReadingMode
import com.zcy.reader.model.BookChapter
import com.zcy.reader.state.LocalReaderConfig
import com.zcy.reader.state.ReaderViewModel
import com.zcy.reader.ui.page.HorizontalPageReader
import com.zcy.reader.ui.page.VerticalScrollReader

@Composable
fun NewReader(chapter: BookChapter) {
    val viewModel: ReaderViewModel = viewModel()
    val config = viewModel.config
    NewReaderTheme(config) {
        ReaderScreen(
            chapter = chapter,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun ReaderScreen(
    chapter: BookChapter,
    modifier: Modifier = Modifier,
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
