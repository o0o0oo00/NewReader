package com.zcy.reader.ui.page

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.zcy.reader.engine.createTextLines
import com.zcy.reader.engine.splitChapter
import com.zcy.reader.state.LocalReaderConfig
import com.zcy.reader.state.LocalReaderPaint

@Composable
fun VerticalScrollReader(
    content: String?,
    modifier: Modifier = Modifier,
    onTap: () -> Unit = {},
    ) {
    val readerConfig = LocalReaderConfig.current
    val paint = LocalReaderPaint.current
    val textConfig = readerConfig.textConfig
    val textLines = remember(content, readerConfig) {
        if (content != null) {
            createTextLines(
                content.splitChapter(),
                textConfig,
                paint
            )
        } else emptyList()
    }

    PageWithGesture(textLines = textLines)

}
