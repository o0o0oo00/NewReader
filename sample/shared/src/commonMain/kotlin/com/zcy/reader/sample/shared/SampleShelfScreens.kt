package com.zcy.reader.sample.shared

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zcy.reader.source.BookSource
import com.zcy.reader.source.SearchResult
import com.zcy.reader.source.SourceEngine
import com.zcy.reader.state.ReaderProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun SampleHomeScreen(
    progress: ReaderProgress?,
    sources: List<BookSource>,
    shelf: List<ShelfBook>,
    shelfProgress: Map<String, ReaderProgress>,
    onOpenLocal: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSources: () -> Unit,
    onOpenBook: (ShelfBook) -> Unit,
    onRemoveBook: (ShelfBook) -> Unit,
    onClearCache: () -> Unit,
) {
    SampleTheme {
        val colors = MaterialTheme.colorScheme
        Box(
            modifier = Modifier
                .fillMaxSize()
                .sampleBackground()
                .safeDrawingPadding()
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxHeight()
                    .align(Alignment.TopCenter)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp),
            ) {
                Spacer(Modifier.height(26.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(Brush.linearGradient(listOf(colors.primary, Color(0xFF6E2617)))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "阅",
                            color = colors.onPrimary,
                            fontFamily = SampleSerif,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 21.sp,
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(
                            text = "NEWREADER · 示例书架",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.primary,
                            letterSpacing = 2.sp,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "我的书房",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.onBackground,
                        )
                    }
                }

                Spacer(Modifier.height(22.dp))
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outlineVariant),
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            BookCover(
                                title = "古文观止",
                                stacked = true,
                                paletteIndex = 0,
                                corner = 12.dp,
                                modifier = Modifier.width(88.dp).height(120.dp),
                            )
                            Spacer(Modifier.width(18.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                SampleTag("本地示例", colors.primaryContainer, colors.onPrimaryContainer)
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "古文观止 · 选读",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = colors.onSurface,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "6 篇公版古文 · 含段评与句评示例",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(12.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(colors.primary)
                                    )
                                    Spacer(Modifier.width(7.dp))
                                    val progressText = progress?.let { p ->
                                        val title = SampleBook.chapters.getOrNull(p.chapterIndex)?.title
                                            ?.substringBefore(" · ").orEmpty()
                                        "上次读到：${title.ifBlank { "第 ${p.chapterIndex + 1} 章" }} · 第 ${p.pageIndex + 1} 页"
                                    } ?: "尚未开始阅读"
                                    Text(
                                        text = progressText,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.primary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = onOpenLocal,
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Text(
                                text = if (progress == null) "开始阅读" else "继续阅读",
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.sp,
                            )
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(26.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "在线书架",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.onBackground,
                            )
                            if (shelf.isNotEmpty()) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${shelf.size} 本",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (sources.isEmpty()) "尚未导入书源" else "已导入 ${sources.size} 个书源",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenSources,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        modifier = Modifier.height(38.dp),
                        border = BorderStroke(1.dp, colors.outline),
                    ) {
                        Text("书源", style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = onOpenSearch,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        modifier = Modifier.height(38.dp),
                    ) {
                        Text("搜索", style = MaterialTheme.typography.labelLarge)
                    }
                }
                Spacer(Modifier.height(14.dp))

                if (shelf.isEmpty()) {
                    SampleEmptyCard(
                        glyph = "书",
                        title = "书架还是空的",
                        description = if (sources.isEmpty()) {
                            "先导入 Legado 书源，再搜索想看的书。书源可以是 JSON、列表链接或 legado:// 导入链接。"
                        } else {
                            "点「搜索」输入书名或作者，找到后加入书架即可阅读。"
                        },
                        actionLabel = if (sources.isEmpty()) "去导入书源" else "去搜索",
                        onAction = if (sources.isEmpty()) onOpenSources else onOpenSearch,
                    )
                } else {
                    shelf.forEach { book ->
                        ShelfCard(
                            book = book,
                            sourceName = sources.firstOrNull { it.url == book.sourceUrl }?.name ?: "书源已删除",
                            progress = shelfProgress[book.key],
                            onOpen = { onOpenBook(book) },
                            onRemove = { onRemoveBook(book) },
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                }

                Spacer(Modifier.height(22.dp))
                HorizontalDivider(color = colors.outlineVariant)
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Compose Multiplatform 驱动 · 书源、书架、设置、进度、书签与已读章节均保存在本地。",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = onClearCache, contentPadding = PaddingValues(horizontal = 8.dp)) {
                        Text(
                            text = "清除缓存",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun ShelfCard(
    book: ShelfBook,
    sourceName: String,
    progress: ReaderProgress?,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    Surface(
        shape = shape,
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant),
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onOpen),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BookCover(
                title = book.name,
                corner = 8.dp,
                modifier = Modifier.width(46.dp).height(62.dp),
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = book.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "${book.author.ifBlank { "佚名" }} · $sourceName",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SampleTag("在线", colors.secondaryContainer, colors.onSecondaryContainer)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (progress != null) {
                            "上次读到 第 ${progress.chapterIndex + 1} 章 · 第 ${progress.pageIndex + 1} 页"
                        } else {
                            "尚未阅读"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (progress != null) colors.primary else colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            TextButton(onClick = onRemove) {
                Text(
                    text = "移除",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun SampleSearchScreen(
    sources: List<BookSource>,
    shelf: List<ShelfBook>,
    history: List<String>,
    onRememberQuery: (String) -> Unit,
    onClearHistory: () -> Unit,
    onOpenSources: () -> Unit,
    onBack: () -> Unit,
    onOpen: (SearchResult) -> Unit,
    onToggleShelf: (ShelfBook) -> Unit,
) {
    val engine = remember { SourceEngine() }
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<SearchResult>>(emptyList()) }
    var message by remember { mutableStateOf<String?>(null) }

    fun runSearch(raw: String = query) {
        val q = raw.trim()
        if (q.isEmpty() || searching) return
        val enabled = sources.filter { it.enabled }
        if (enabled.isEmpty()) {
            message = "没有启用的书源，请先到「书源」导入并启用"
            return
        }
        onRememberQuery(q)
        scope.launch {
            searching = true
            searched = true
            results = emptyList()
            message = null
            val attempts = coroutineScope {
                enabled.map { src ->
                    async { runCatching { withContext(Dispatchers.Default) { engine.search(src, q) } } }
                }.awaitAll()
            }
            results = attempts.flatMap { it.getOrDefault(emptyList()) }.distinctBy { it.sourceId + "|" + it.bookUrl }
            val failed = attempts.count { it.isFailure }
            message = when {
                results.isNotEmpty() && failed > 0 -> "找到 ${results.size} 条结果（$failed 个书源出错）"
                results.isNotEmpty() -> "找到 ${results.size} 条结果"
                failed > 0 -> "搜索失败（$failed 个书源出错），请检查网络或书源规则"
                else -> "没有找到相关书籍"
            }
            searching = false
        }
    }

    SampleTheme {
        val colors = MaterialTheme.colorScheme
        Box(
            modifier = Modifier
                .fillMaxSize()
                .sampleBackground()
                .safeDrawingPadding()
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxHeight()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 22.dp),
            ) {
                Spacer(Modifier.height(8.dp))
                SampleTopBar(
                    title = "搜索",
                    onBack = onBack,
                    subtitle = if (sources.none { it.enabled }) "没有已启用的书源" else "在 ${sources.count { it.enabled }} 个已启用书源中查找",
                )
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("书名或作者", style = MaterialTheme.typography.bodyMedium) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = sampleTextFieldColors(),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        trailingIcon = if (query.isNotEmpty()) {
                            {
                                IconButton(onClick = { query = "" }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "清空",
                                        tint = colors.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        } else {
                            null
                        },
                    )
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = { runSearch() },
                        enabled = query.isNotBlank() && !searching,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.height(56.dp),
                        contentPadding = PaddingValues(horizontal = 18.dp),
                    ) {
                        if (searching) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = colors.onPrimary,
                            )
                        } else {
                            Text("搜索", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                when {
                    searching -> {
                        StatusCard(text = "正在搜索 ${sources.count { it.enabled }} 个书源…", showProgress = true)
                    }

                    !searched -> {
                        message?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.error,
                            )
                            Spacer(Modifier.height(12.dp))
                        }
                        if (sources.isEmpty()) {
                            SampleEmptyCard(
                                glyph = "源",
                                title = "还没有书源",
                                description = "先导入 Legado 书源，再回来搜索想看的书。",
                                actionLabel = "去导入书源",
                                onAction = onOpenSources,
                            )
                        } else {
                            if (history.isNotEmpty()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "最近搜索",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.onSurfaceVariant,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(
                                        onClick = onClearHistory,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    ) {
                                        Text(
                                            text = "清空",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.onSurfaceVariant,
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(history, key = { it }) { word ->
                                        SearchSuggestionChip(word) {
                                            query = word
                                            runSearch(word)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(16.dp))
                            }
                            Text(
                                text = "试试搜索",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("斗罗大陆", "诡秘之主", "雪中悍刀行").forEach { word ->
                                    SearchSuggestionChip(word) {
                                        query = word
                                        runSearch(word)
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        message?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(10.dp))
                        }
                        if (results.isEmpty()) {
                            SampleEmptyCard(
                                glyph = "寻",
                                title = "没有找到相关书籍",
                                description = "换个书名或作者再试试；公网书源多数依赖 JS 规则，简版会跳过。",
                            )
                        } else {
                            LazyColumn(modifier = Modifier.fillMaxSize()) {
                                items(results, key = { it.sourceId + "|" + it.bookUrl }) { result ->
                                    val book = result.toShelfBook()
                                    val inShelf = shelf.any { it.key == book.key }
                                    SearchResultCard(
                                        result = result,
                                        inShelf = inShelf,
                                        onOpen = { onOpen(result) },
                                        onToggleShelf = { onToggleShelf(book) },
                                    )
                                    Spacer(Modifier.height(10.dp))
                                }
                                item { Spacer(Modifier.height(16.dp)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchSuggestionChip(text: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(50),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = colors.onSurface,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun StatusCard(text: String, showProgress: Boolean) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showProgress) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = colors.primary,
                )
                Spacer(Modifier.width(12.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SearchResultCard(
    result: SearchResult,
    inShelf: Boolean,
    onOpen: () -> Unit,
    onToggleShelf: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    Surface(
        shape = shape,
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant),
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onOpen),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(start = 14.dp, top = 14.dp, end = 10.dp, bottom = 4.dp)) {
            Row {
                BookCover(
                    title = result.name,
                    corner = 8.dp,
                    modifier = Modifier.width(48.dp).height(66.dp),
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = result.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = result.author.ifBlank { "佚名" },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SampleTag(result.sourceName, colors.primaryContainer, colors.onPrimaryContainer)
                        if (result.kind.isNotBlank()) {
                            SampleTag(result.kind, colors.surfaceVariant, colors.onSurfaceVariant)
                        }
                    }
                }
            }
            if (result.intro.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = result.intro,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 4.dp),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onToggleShelf) {
                    Text(
                        text = if (inShelf) "移出书架" else "加入书架",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (inShelf) colors.onSurfaceVariant else colors.primary,
                    )
                }
                Spacer(Modifier.width(2.dp))
                Button(
                    onClick = onOpen,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    modifier = Modifier.height(38.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
                ) {
                    Text("阅读", style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.width(4.dp))
            }
        }
    }
}

@Composable
internal fun SampleSourcesScreen(
    sources: List<BookSource>,
    onBack: () -> Unit,
    onImport: suspend (String) -> String,
    onToggle: (BookSource, Boolean) -> Unit,
    onDelete: (BookSource) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf(false) }

    SampleTheme {
        val colors = MaterialTheme.colorScheme
        Box(
            modifier = Modifier
                .fillMaxSize()
                .sampleBackground()
                .safeDrawingPadding()
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxHeight()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 22.dp),
            ) {
                Spacer(Modifier.height(8.dp))
                SampleTopBar(
                    title = "书源",
                    onBack = onBack,
                    subtitle = if (sources.isEmpty()) "导入 Legado 书源开始阅读" else "已导入 ${sources.size} 个 · ${sources.count { it.enabled }} 个启用",
                )
                Spacer(Modifier.height(18.dp))
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outlineVariant),
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                        Text(
                            text = "导入书源",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "支持 Legado 书源 JSON、书源列表链接或 legado:// 导入链接。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = text,
                            onValueChange = { text = it },
                            modifier = Modifier.fillMaxWidth().height(116.dp),
                            placeholder = {
                                Text(
                                    text = "粘贴书源 JSON、列表链接或 legado://import/bookSource?src=...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = sampleTextFieldColors(),
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Button(
                                onClick = {
                                    if (importing) return@Button
                                    scope.launch {
                                        importing = true
                                        val msg = onImport(text)
                                        importing = false
                                        status = msg
                                        if (msg.startsWith("已导入")) text = ""
                                    }
                                },
                                enabled = text.isNotBlank() && !importing,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.height(44.dp),
                            ) {
                                if (importing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = colors.onPrimary,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("导入中…")
                                } else {
                                    Text("导入书源", fontWeight = FontWeight.SemiBold)
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            status?.let { msg ->
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (msg.startsWith("已导入")) colors.primary else colors.error,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                if (sources.isEmpty()) {
                    SampleEmptyCard(
                        glyph = "源",
                        title = "还没有书源",
                        description = "粘贴 Legado 书源 JSON、书源列表链接或 legado:// 导入链接到上方导入。简版支持 CSS、JSONPath 等非 JS 规则。",
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "已导入书源",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onBackground,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${sources.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(sources, key = { it.url }) { source ->
                            SourceCard(
                                source = source,
                                onToggle = { onToggle(source, it) },
                                onDelete = { onDelete(source) },
                            )
                            Spacer(Modifier.height(10.dp))
                        }
                        item { Spacer(Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceCard(
    source: BookSource,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant),
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (source.enabled) colors.primaryContainer else colors.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = source.name.take(1).ifBlank { "源" },
                    fontFamily = SampleSerif,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 17.sp,
                    color = if (source.enabled) colors.onPrimaryContainer else colors.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = source.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (source.group.isNotBlank()) {
                        Spacer(Modifier.width(6.dp))
                        SampleTag(source.group, colors.secondaryContainer, colors.onSecondaryContainer)
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = source.url,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Switch(checked = source.enabled, onCheckedChange = onToggle)
            IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "删除",
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
