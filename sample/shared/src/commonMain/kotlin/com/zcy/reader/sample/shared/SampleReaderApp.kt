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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zcy.reader.cache.ChapterCache
import com.zcy.reader.cache.JsonFileChapterCache
import com.zcy.reader.event.ReaderEvent
import com.zcy.reader.model.Chapter
import com.zcy.reader.model.ChapterContent
import com.zcy.reader.model.ChapterContentLoader
import com.zcy.reader.source.BookSource
import com.zcy.reader.source.HttpRequest
import com.zcy.reader.source.SourceEngine
import com.zcy.reader.source.defaultHttpFetcher
import com.zcy.reader.state.ReaderProgress
import com.zcy.reader.state.ReaderStateStore
import com.zcy.reader.ui.ReaderScreen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class CommentSheetData(
    val title: String,
    val subtitle: String,
    val comments: List<SampleComment>,
)

/** 粘贴内容若是书源列表网址或 Legado 导入链接，返回要下载的 JSON 地址。 */
private fun sourceLink(text: String): String? {
    val t = text.trim()
    if (t.startsWith("legado://import/booksource", ignoreCase = true)) {
        val src = Regex("[?&]src=([^&\\s]+)").find(t)?.groupValues?.get(1) ?: return null
        return percentDecode(src)
    }
    val first = t.lineSequence().firstOrNull()?.trim().orEmpty()
    return if (first.startsWith("http://", true) || first.startsWith("https://", true)) first else null
}

private fun percentDecode(s: String): String {
    val out = StringBuilder()
    var i = 0
    while (i < s.length) {
        val c = s[i]
        if (c == '%' && i + 2 < s.length) {
            val code = s.substring(i + 1, i + 3).toIntOrNull(16)
            if (code != null) {
                out.append(code.toChar())
                i += 3
                continue
            }
        }
        out.append(c)
        i++
    }
    return out.toString()
}

private sealed interface Route {
    data object Home : Route
    data object Search : Route
    data object Sources : Route
    data object LocalReader : Route
    data class OnlineReader(
        val book: ShelfBook,
        val chapters: List<Chapter>,
        val loader: ChapterContentLoader,
    ) : Route
}

private fun localComment(chapterId: String, event: ReaderEvent): CommentSheetData? = when (event) {
    is ReaderEvent.ParagraphCommentClick -> {
        val comment = event.comment
        CommentSheetData(
            title = "段评 · 第 ${comment.paragraphIndex + 1} 段",
            subtitle = buildString {
                append("共 ${comment.totalCount} 条")
                if (comment.myCount > 0) append(" · 我发过 ${comment.myCount} 条")
                if (comment.authorCommented) append(" · 作者参与")
            },
            comments = SampleBook.paragraphThread(chapterId, comment.paragraphIndex),
        )
    }
    is ReaderEvent.SentenceCommentClick -> CommentSheetData(
        title = "句评",
        subtitle = SampleBook.sentenceText(chapterId, event.sentenceIndex).ifBlank { "第 ${event.sentenceIndex + 1} 句" },
        comments = SampleBook.sentenceThread(chapterId, event.sentenceIndex),
    )
    else -> null
}

/**
 * 双端 sample 共用的示例应用：书架首页 → 本地示例书 / 在线书源（搜索、书源管理、在线阅读），
 * 阅读界面统一嵌入 :reader 的 ReaderScreen；书源解析与抓取由 :source 模块提供。
 */
@OptIn(ExperimentalComposeUiApi::class)
@Suppress("DEPRECATION")
@Composable
fun SampleReaderApp(stateStore: ReaderStateStore, dataDir: String) {
    val repo = remember(dataDir) { SampleRepository(dataDir) }
    val chapterCache: ChapterCache = remember(dataDir) { JsonFileChapterCache("$dataDir/chapters") }
    val engine = remember { SourceEngine() }
    val scope = rememberCoroutineScope()

    var route by remember { mutableStateOf<Route>(Route.Home) }
    var progress by remember { mutableStateOf<ReaderProgress?>(null) }
    var sources by remember { mutableStateOf<List<BookSource>>(emptyList()) }
    var shelf by remember { mutableStateOf<List<ShelfBook>>(emptyList()) }
    var notice by remember { mutableStateOf<String?>(null) }
    var opening by remember { mutableStateOf(false) }
    var openJob by remember { mutableStateOf<Job?>(null) }
    var searchHistory by remember { mutableStateOf<List<String>>(emptyList()) }
    var shelfProgress by remember { mutableStateOf<Map<String, ReaderProgress>>(emptyMap()) }

    LaunchedEffect(Unit) {
        sources = repo.loadSources()
        shelf = repo.loadShelf()
        searchHistory = repo.loadSearchHistory()
    }
    LaunchedEffect(route, shelf) {
        if (route == Route.Home) {
            progress = runCatching { stateStore.loadProgress(SampleBook.id) }.getOrNull()
            shelfProgress = shelf.mapNotNull { b ->
                runCatching { stateStore.loadProgress(onlineBookId(b)) }.getOrNull()?.let { b.key to it }
            }.toMap()
        }
    }
    LaunchedEffect(notice) {
        if (notice != null) {
            delay(2400)
            notice = null
        }
    }

    fun updateSources(list: List<BookSource>) {
        sources = list
        scope.launch { repo.saveSources(list) }
    }

    fun updateShelf(list: List<ShelfBook>) {
        shelf = list
        scope.launch { repo.saveShelf(list) }
    }

    fun toggleShelf(book: ShelfBook) {
        updateShelf(if (shelf.any { it.key == book.key }) shelf.filterNot { it.key == book.key } else shelf + book)
    }

    fun openBook(book: ShelfBook) {
        if (opening) return
        val source = sources.firstOrNull { it.url == book.sourceUrl }
        if (source == null) {
            notice = "找不到对应书源，请先导入"
            return
        }
        openJob?.cancel()
        openJob = scope.launch {
            opening = true
            try {
                val list = withContext(Dispatchers.Default) { engine.toc(source, book.bookUrl) }
                if (list.isEmpty()) {
                    notice = "目录为空，书源规则可能不匹配"
                    return@launch
                }
                val chapters = list.mapIndexed { i, c -> Chapter(id = c.url, title = c.title, index = i, updatedAt = c.updatedAt) }
                val loader = ChapterContentLoader { chapterId ->
                    withContext(Dispatchers.Default) { ChapterContent(content = engine.content(source, chapterId)) }
                }
                route = Route.OnlineReader(book, chapters, loader)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                notice = "目录加载失败：${e.message ?: e::class.simpleName ?: "网络错误"}"
            } finally {
                opening = false
                openJob = null
            }
        }
    }

    BackHandler(enabled = opening || route != Route.Home) {
        if (opening) {
            openJob?.cancel()
            openJob = null
            opening = false
        } else {
            route = Route.Home
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (val r = route) {
            Route.Home -> SampleHomeScreen(
                progress = progress,
                sources = sources,
                shelf = shelf,
                shelfProgress = shelfProgress,
                onOpenLocal = { route = Route.LocalReader },
                onOpenSearch = { route = Route.Search },
                onOpenSources = { route = Route.Sources },
                onOpenBook = ::openBook,
                onRemoveBook = { b ->
                    updateShelf(shelf.filterNot { it.key == b.key })
                    scope.launch { chapterCache.clearBook(onlineBookId(b)) }
                },
                onClearCache = {
                    scope.launch {
                        chapterCache.clearAll()
                        notice = "已清除章节缓存"
                    }
                },
            )

            Route.Search -> SampleSearchScreen(
                sources = sources,
                shelf = shelf,
                history = searchHistory,
                onRememberQuery = { raw ->
                    val updated = rememberSearchQuery(searchHistory, raw)
                    if (updated != searchHistory) {
                        searchHistory = updated
                        scope.launch { repo.saveSearchHistory(updated) }
                    }
                },
                onClearHistory = {
                    if (searchHistory.isNotEmpty()) {
                        searchHistory = emptyList()
                        scope.launch { repo.saveSearchHistory(emptyList()) }
                    }
                },
                onOpenSources = { route = Route.Sources },
                onBack = { route = Route.Home },
                onOpen = { result ->
                    val book = result.toShelfBook()
                    if (shelf.none { it.key == book.key }) updateShelf(shelf + book)
                    openBook(book)
                },
                onToggleShelf = ::toggleShelf,
            )

            Route.Sources -> SampleSourcesScreen(
                sources = sources,
                onBack = { route = Route.Home },
                onImport = { raw ->
                    val link = sourceLink(raw)
                    val fetched: Result<String>? = if (link == null) null else runCatching {
                        withContext(Dispatchers.Default) { defaultHttpFetcher().fetch(HttpRequest(link)).body }
                    }
                    if (fetched != null && fetched.isFailure) {
                        val e = fetched.exceptionOrNull()
                        "下载书源失败：${e?.message ?: e?.let { it::class.simpleName } ?: "网络错误"}"
                    } else {
                        val (merged, count) = repo.importSources(sources, fetched?.getOrNull() ?: raw)
                        if (count == 0) {
                            "无法解析：需要 Legado 书源 JSON（含 bookSourceName / bookSourceUrl）"
                        } else {
                            updateSources(merged)
                            "已导入 $count 个书源，当前共 ${merged.size} 个"
                        }
                    }
                },
                onToggle = { src, enabled ->
                    updateSources(sources.map { if (it.url == src.url) it.copy(enabled = enabled) else it })
                },
                onDelete = { src -> updateSources(sources.filterNot { it.url == src.url }) },
            )

            Route.LocalReader -> ReaderSession(
                bookId = SampleBook.id,
                chapters = SampleBook.chapters,
                loader = SampleBook.loader,
                stateStore = stateStore,
                chapterCache = chapterCache,
                onBack = { route = Route.Home },
                onNotice = { notice = it },
                resolveComment = ::localComment,
            )

            is Route.OnlineReader -> ReaderSession(
                bookId = onlineBookId(r.book),
                chapters = r.chapters,
                loader = r.loader,
                stateStore = stateStore,
                chapterCache = chapterCache,
                onBack = { route = Route.Home },
                onNotice = { notice = it },
                resolveComment = null,
            )
        }

        if (opening) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color(0x66201A14)),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SampleColors.surface,
                    shadowElevation = 8.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = SampleColors.primary,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "正在加载目录…",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = SampleColors.onSurface,
                        )
                    }
                }
            }
        }

        notice?.let { text ->
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 56.dp, start = 20.dp, end = 20.dp),
                shape = RoundedCornerShape(14.dp),
                color = Color(0xF226201A),
                contentColor = Color(0xFFFBF3E4),
                shadowElevation = 6.dp,
            ) {
                Text(
                    text = text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }
    }
}

private fun onlineBookId(book: ShelfBook): String = "online:${book.sourceUrl}|${book.bookUrl}"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReaderSession(
    bookId: String,
    chapters: List<Chapter>,
    loader: ChapterContentLoader,
    stateStore: ReaderStateStore,
    chapterCache: ChapterCache,
    onBack: () -> Unit,
    onNotice: (String) -> Unit,
    resolveComment: ((chapterId: String, event: ReaderEvent) -> CommentSheetData?)?,
) {
    var currentChapterIndex by remember(bookId) { mutableIntStateOf(0) }
    var commentSheet by remember(bookId) { mutableStateOf<CommentSheetData?>(null) }

    LaunchedEffect(bookId) {
        runCatching { stateStore.loadProgress(bookId) }.getOrNull()?.let {
            currentChapterIndex = it.chapterIndex.coerceIn(0, chapters.lastIndex.coerceAtLeast(0))
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        ReaderScreen(
            bookId = bookId,
            chapters = chapters,
            chapterLoader = loader,
            stateStore = stateStore,
            chapterCache = chapterCache,
            onBack = onBack,
            onEvent = { event ->
                val chapterId = chapters.getOrNull(currentChapterIndex)?.id ?: chapters.firstOrNull()?.id.orEmpty()
                when (event) {
                    is ReaderEvent.ParagraphCommentClick, is ReaderEvent.SentenceCommentClick ->
                        resolveComment?.invoke(chapterId, event)?.let { commentSheet = it }
                    is ReaderEvent.SelectionChanged ->
                        event.info?.takeIf { it.paragraphIndex >= 0 }?.let { onNotice("已选中第 ${it.paragraphIndex + 1} 段") }
                    is ReaderEvent.ChapterChanged -> {
                        currentChapterIndex = event.index
                        onNotice("第 ${event.index + 1} 章 · ${event.chapter.title}")
                    }
                    ReaderEvent.EmptyAreaTap -> {}
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
    }

    commentSheet?.let { data ->
        SampleTheme {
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
