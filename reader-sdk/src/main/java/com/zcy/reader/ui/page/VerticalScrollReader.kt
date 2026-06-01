package com.zcy.reader.ui.page

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.zcy.reader.engine.createTextLines
import com.zcy.reader.engine.splitChapter
import com.zcy.reader.model.BookChapter
import com.zcy.reader.state.LocalReaderConfig
import com.zcy.reader.state.LocalReaderPaint

@Composable
fun VerticalScrollReader(
    chapter: BookChapter?,
    modifier: Modifier = Modifier,
    onTap: () -> Unit = {},
    ) {
    val readerConfig = LocalReaderConfig.current
    val paint = LocalReaderPaint.current
    val textConfig = readerConfig.textConfig
    val textLines = remember(chapter, readerConfig) {
        chapter?.let {
            createTextLines(
                it.content.splitChapter(),
                textConfig,
                paint
            )
        } ?: emptyList()
    }

    PageWithGesture(textLines = textLines)

}
