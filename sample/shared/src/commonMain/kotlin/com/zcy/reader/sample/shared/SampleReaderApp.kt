package com.zcy.reader.sample.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zcy.reader.event.ReaderEvent
import com.zcy.reader.state.ReaderProgress
import com.zcy.reader.state.ReaderStateStore
import com.zcy.reader.ui.ReaderScreen
import kotlinx.coroutines.delay

private val SampleColors = lightColorScheme(
    primary = Color(0xFF2F6B5E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD2EAE4),
    onPrimaryContainer = Color(0xFF0D2B24),
    background = Color(0xFFF5F7F6),
    onBackground = Color(0xFF1F2328),
    surface = Color.White,
    onSurface = Color(0xFF2B2F33),
    surfaceVariant = Color(0xFFE5E9EB),
    onSurfaceVariant = Color(0xFF58616A),
    outlineVariant = Color(0xFFD3DADF),
)

private data class CommentSheetData(
    val title: String,
    val subtitle: String,
    val comments: List<SampleComment>,
)

/**
 * 双端 sample 共用的示例应用：书架首页（宿主壳）→ 嵌入 ReaderScreen，
 * 演示宿主只需提供章节目录、章节加载器和持久化实现，以及批注列表弹层。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SampleReaderApp(stateStore: ReaderStateStore) {
    var opened by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf<ReaderProgress?>(null) }
    LaunchedEffect(opened) {
        if (!opened) progress = runCatching { stateStore.loadProgress(SampleBook.id) }.getOrNull()
    }

    if (!opened) {
        SampleHome(progress = progress, onOpen = { opened = true })
        return
    }

    val chapters = remember { SampleBook.chapters }
    val loader = remember { SampleBook.loader }
    var notice by remember { mutableStateOf<String?>(null) }
    var currentChapterIndex by remember { mutableIntStateOf(0) }
    var commentSheet by remember { mutableStateOf<CommentSheetData?>(null) }

    LaunchedEffect(Unit) {
        runCatching { stateStore.loadProgress(SampleBook.id) }.getOrNull()?.let {
            currentChapterIndex = it.chapterIndex.coerceIn(0, chapters.lastIndex)
        }
    }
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
            onBack = { opened = false },
            onEvent = { event ->
                val chapterId = chapters.getOrNull(currentChapterIndex)?.id ?: chapters.first().id
                when (event) {
                    is ReaderEvent.ParagraphCommentClick -> {
                        val comment = event.comment
                        commentSheet = CommentSheetData(
                            title = "段评 · 第 ${comment.paragraphIndex + 1} 段",
                            subtitle = buildString {
                                append("共 ${comment.totalCount} 条")
                                if (comment.myCount > 0) append(" · 我发过 ${comment.myCount} 条")
                                if (comment.authorCommented) append(" · 作者参与")
                            },
                            comments = SampleBook.paragraphThread(chapterId, comment.paragraphIndex),
                        )
                    }
                    is ReaderEvent.SentenceCommentClick -> {
                        val sentence = SampleBook.sentenceText(chapterId, event.sentenceIndex)
                        commentSheet = CommentSheetData(
                            title = "句评",
                            subtitle = sentence.ifBlank { "第 ${event.sentenceIndex + 1} 句" },
                            comments = SampleBook.sentenceThread(chapterId, event.sentenceIndex),
                        )
                    }
                    is ReaderEvent.SelectionChanged ->
                        event.info?.takeIf { it.paragraphIndex >= 0 }?.let { notice = "已选中第 ${it.paragraphIndex + 1} 段" }
                    is ReaderEvent.ChapterChanged -> {
                        currentChapterIndex = event.index
                        notice = "第 ${event.index + 1} 章 · ${event.chapter.title}"
                    }
                    ReaderEvent.EmptyAreaTap -> {}
                }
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

    commentSheet?.let { data ->
        MaterialTheme(colorScheme = SampleColors) {
            ModalBottomSheet(
                onDismissRequest = { commentSheet = null },
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                CommentSheetContent(data)
            }
        }
    }
}

@Composable
private fun CommentSheetContent(data: CommentSheetData) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
    ) {
        Text(
            text = data.title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (data.subtitle.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = data.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        data.comments.forEach { comment ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = comment.author.takeLast(1),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = comment.author,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = comment.meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = comment.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        }
    }
}

@Composable
private fun SampleHome(progress: ReaderProgress?, onOpen: () -> Unit) {
    MaterialTheme(colorScheme = SampleColors) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .safeDrawingPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp),
            ) {
                Spacer(Modifier.height(36.dp))
                Text(
                    text = "NewReader",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "示例书架 · 演示宿主壳如何嵌入 :reader 模块",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(28.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .width(84.dp)
                                    .height(116.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFF2F6B5E), Color(0xFF1B4038))
                                        )
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "古\n文\n观\n止",
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    lineHeight = 22.sp,
                                    textAlign = TextAlign.Center,
                                )
                            }
                            Spacer(Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "古文观止 · 选读",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "6 篇公版古文 · 含段评与句评示例",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(10.dp))
                                val progressText = progress?.let { p ->
                                    val title = SampleBook.chapters.getOrNull(p.chapterIndex)?.title
                                        ?.substringBefore(" · ").orEmpty()
                                    "上次读到：${title.ifBlank { "第 ${p.chapterIndex + 1} 章" }} · 第 ${p.pageIndex + 1} 页"
                                } ?: "尚未开始阅读"
                                Text(
                                    text = progressText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(Modifier.height(18.dp))
                        Button(
                            onClick = onOpen,
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(
                                text = if (progress == null) "开始阅读" else "继续阅读",
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
                Text(
                    text = "阅读器由 Compose Multiplatform 驱动；设置、进度与书签会自动保存在本地。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
