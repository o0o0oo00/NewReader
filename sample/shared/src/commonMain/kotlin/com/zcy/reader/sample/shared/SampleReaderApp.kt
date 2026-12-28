package com.zcy.reader.sample.shared

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zcy.reader.event.ReaderEvent
import com.zcy.reader.state.ReaderStateStore
import com.zcy.reader.ui.ReaderScreen
import kotlinx.coroutines.delay

/**
 * 双端 sample 共用的示例阅读页：直接嵌入 ReaderScreen，演示宿主只需提供
 * 章节目录、章节加载器和持久化实现。
 */
@Composable
fun SampleReaderApp(
    stateStore: ReaderStateStore,
    onBack: (() -> Unit)? = null,
) {
    val chapters = remember { SampleBook.chapters }
    val loader = remember { SampleBook.loader }
    var notice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(notice) {
        if (notice != null) {
            delay(2400)
            notice = null
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        ReaderScreen(
            bookId = SampleBook.id,
            chapters = chapters,
            chapterLoader = loader,
            stateStore = stateStore,
            onBack = onBack,
            onEvent = { event ->
                val message = when (event) {
                    is ReaderEvent.ParagraphCommentClick ->
                        "段评 · 第 ${event.comment.paragraphIndex + 1} 段共 ${event.comment.totalCount} 条"
                    is ReaderEvent.SentenceCommentClick ->
                        "句评 · ${event.text}"
                    is ReaderEvent.SelectionChanged ->
                        event.info?.takeIf { it.paragraphIndex >= 0 }?.let { "已选中第 ${it.paragraphIndex + 1} 段" }
                    is ReaderEvent.ChapterChanged ->
                        "第 ${event.index + 1} 章 · ${event.chapter.title}"
                    ReaderEvent.EmptyAreaTap -> null
                }
                if (message != null) notice = message
            },
            modifier = Modifier.fillMaxSize(),
        )

        notice?.let { text ->
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 58.dp, start = 16.dp, end = 16.dp),
                shape = RoundedCornerShape(10.dp),
                color = Color(0xE61F2933),
                contentColor = Color.White,
                shadowElevation = 4.dp,
            ) {
                Text(
                    text = text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}
