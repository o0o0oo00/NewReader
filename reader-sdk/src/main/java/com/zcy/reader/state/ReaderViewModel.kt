package com.zcy.reader.state

import android.app.Application
import android.text.TextPaint
import android.view.Window
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zcy.reader.config.LongPressAction
import com.zcy.reader.config.PageFlipAnimation
import com.zcy.reader.config.ReaderConfig
import com.zcy.reader.config.ReaderTextConfig
import com.zcy.reader.config.SelectionInfo
import com.zcy.reader.engine.AndroidScreenInfoProvider
import com.zcy.reader.engine.AndroidTextMeasurer
import com.zcy.reader.engine.PageInfo
import com.zcy.reader.engine.ScreenInfoProvider
import com.zcy.reader.engine.createTextLines
import com.zcy.reader.engine.splitChapter
import com.zcy.reader.event.ReaderEvent
import com.zcy.reader.model.Chapter
import com.zcy.reader.model.ChapterContentLoader
import com.zcy.reader.model.TextLine
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** 章节加载状态 */
enum class ChapterLoadState { INIT, LOADING, DONE, ERROR }

/** 单个章节的可观察状态包装 */
class ChapterHolder(val chapter: Chapter) {
    var pages: List<PageInfo> by mutableStateOf(emptyList())
    var loadState: ChapterLoadState by mutableStateOf(ChapterLoadState.INIT)
    var errorMessage: String? by mutableStateOf(null)
}

class ReaderViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        private const val MAX_CACHE = 10
    }

    val readerPrefs = ReaderPrefs(application)

    // ── 设置 ──

    var config: ReaderConfig by mutableStateOf(ReaderConfig())
        private set

    // ── 布局参数 ──

    var layoutTextConfig: ReaderTextConfig? = null
    var layoutPaint: TextPaint? = null
    var layoutScreenHeightPx: Int = 0
    var layoutTopPaddingPx: Int = 0
    var layoutBottomPaddingPx: Int = 0

    fun setLayoutParams(
        textConfig: ReaderTextConfig,
        paint: TextPaint,
        screenHeightPx: Int,
        topPaddingPx: Int = 0,
        bottomPaddingPx: Int = 0,
    ) {
        val heightChanged = layoutScreenHeightPx != 0 && layoutScreenHeightPx != screenHeightPx
        layoutTextConfig = textConfig
        layoutPaint = paint
        layoutScreenHeightPx = screenHeightPx
        layoutTopPaddingPx = topPaddingPx
        layoutBottomPaddingPx = bottomPaddingPx
        if (heightChanged && chapterHolders.isNotEmpty()) {
            for (holder in chapterHolders) {
                holder.pages = emptyList()
            }
        }
    }

    private val screenInfo: ScreenInfoProvider = AndroidScreenInfoProvider(application)
    private var textMeasurer: AndroidTextMeasurer? = null

    private fun getTextMeasurer(paint: TextPaint): AndroidTextMeasurer {
        val existing = textMeasurer
        if (existing != null) return existing
        val new = AndroidTextMeasurer(paint)
        textMeasurer = new
        return new
    }

    fun updateConfig(newConfig: ReaderConfig) {
        val oldConfig = config
        config = newConfig
        val layoutChanged = oldConfig.textConfig != newConfig.textConfig
            || oldConfig.fontFamily != newConfig.fontFamily
            || oldConfig.topFixedPaddingDp != newConfig.topFixedPaddingDp
            || oldConfig.bottomAdPaddingDp != newConfig.bottomAdPaddingDp
        if (layoutChanged) {
            for (holder in chapterHolders) {
                holder.pages = emptyList()
            }
            textMeasurer = null
        }
        viewModelScope.launch { readerPrefs.saveConfig(newConfig) }
    }

    // ── 亮度 ──

    private var _window: Window? = null

    fun attachWindow(window: Window) {
        _window = window
        applyBrightness()
    }

    fun applyBrightness() {
        val w = _window ?: return
        val attrs = w.attributes
        attrs.screenBrightness = config.brightness.coerceIn(0.01f, 1f)
        w.attributes = attrs
    }

    fun setBrightness(value: Float) {
        updateConfig(config.copy(brightness = value.coerceIn(0.01f, 1f)))
        applyBrightness()
    }

    // ── 弹窗 ──

    private var isShowSettings by mutableStateOf(false)
    fun toggleSettings() {
        isShowSettings = !isShowSettings
    }
    fun settingState() = isShowSettings

    var showToc by mutableStateOf(false)
        private set
    fun toggleToc() { showToc = !showToc }

    // ── 工具栏 ──

    var showBars by mutableStateOf(true)
        private set

    fun toggleBars() {
        showBars = !showBars
    }

    // ── 阅读状态（持久化） ──

    /** 当前显示的章节索引（用于 SeekBar / TOC） */
    var currentChapterIndex by mutableIntStateOf(0)

    var currentChapterTitle: String by mutableStateOf("")

    /** 对应的 LazyList item 索引，用于进度恢复 */
    var currentItemIndex: Int = 0

    /** 当前可见页码（1-based，跨章节全局编号） */
    var currentPageNumber by mutableIntStateOf(1)

    /** 已加载章节的总页数（随懒加载动态更新） */
    var totalPages by mutableIntStateOf(0)

    private var stateRestored = false

    suspend fun restoreState(chaptersSize: Int) {
        if (stateRestored) return
        stateRestored = true
        val savedConfig = readerPrefs.loadConfig()
        config = savedConfig
        applyBrightness()
        val (ci, ii) = readerPrefs.loadPosition()
        currentChapterIndex = ci.coerceIn(0, (chaptersSize - 1).coerceAtLeast(0))
        currentItemIndex = ii
    }

    fun onChapterChanged(chapterIdx: Int, itemIdx: Int) {
        currentChapterIndex = chapterIdx
        currentItemIndex = itemIdx
        viewModelScope.launch { readerPrefs.savePosition(chapterIdx, itemIdx) }
    }

    // ── 章节管理 ──

    private var chapters: List<Chapter> = emptyList()
    private var contentLoader: ChapterContentLoader? = null

    val chapterHolders = mutableStateListOf<ChapterHolder>()

    private val contentCache = object : LinkedHashMap<String, String>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
            size > MAX_CACHE
    }

    fun getCachedPages(chapterId: String): List<PageInfo>? {
        val idx = chapterHolders.indexOfFirst { it.chapter.id == chapterId }
        if (idx < 0) return null
        val pages = chapterHolders[idx].pages
        return pages.ifEmpty { null }
    }

    suspend fun getOrLoadPages(
        chapterId: String,
        textConfig: ReaderTextConfig,
        paint: TextPaint,
        screenHeightPx: Int,
        topPadding: Int = 0,
        bottomPadding: Int = 0,
        firstPageTopPadding: Int = 0,
    ): List<PageInfo> {
        val idx = chapterHolders.indexOfFirst { it.chapter.id == chapterId }
        if (idx < 0) return emptyList()
        val holder = chapterHolders[idx]

        if (holder.loadState == ChapterLoadState.DONE && holder.pages.isNotEmpty()) {
            return holder.pages
        }

        holder.loadState = ChapterLoadState.LOADING
        holder.errorMessage = null

        val content: String
        try {
            val contentFromCache = contentCache[chapterId]
            if (contentFromCache != null) {
                content = contentFromCache
            } else {
                val loaded = contentLoader?.load(chapterId)
                val c = loaded?.content
                if (c.isNullOrBlank()) {
                    holder.loadState = ChapterLoadState.ERROR
                    holder.errorMessage = "章节内容为空"
                    return emptyList()
                }
                contentCache[chapterId] = c
                content = c
            }
        } catch (e: Exception) {
            holder.loadState = ChapterLoadState.ERROR
            holder.errorMessage = e.message ?: "加载失败"
            return emptyList()
        }

        try {
            val measurer = getTextMeasurer(paint)
            val pages = createTextLines(
                content.splitChapter(), textConfig, screenInfo, measurer,
                screenHeightPx = screenHeightPx,
                topPadding = topPadding,
                bottomPadding = bottomPadding,
                firstPageTopPadding = firstPageTopPadding,
                paragraphCommentInfo = holder.chapter.paragraphCommentInfo ?: emptyList(),
                commentedSentenceIndices = holder.chapter.commentedSentenceIndices ?: emptySet(),
            )
            holder.pages = pages
            holder.loadState = ChapterLoadState.DONE
            return pages
        } catch (e: Exception) {
            holder.loadState = ChapterLoadState.ERROR
            holder.errorMessage = "排版失败：${e.message}"
            return emptyList()
        }
    }

    fun getCachedTextLines(chapterId: String): List<TextLine>? {
        val idx = chapterHolders.indexOfFirst { it.chapter.id == chapterId }
        if (idx < 0) return null
        return chapterHolders[idx].pages.firstOrNull()?.lines
    }

    suspend fun loadChapterNeighborhood(
        cid: Int,
        firstPageTopPadding: Int = 0,
    ) {
        if (cid !in chapterHolders.indices) return
        val tc = layoutTextConfig ?: return
        val p = layoutPaint ?: return
        val sh = layoutScreenHeightPx
        val tp = layoutTopPaddingPx
        val bp = layoutBottomPaddingPx

        coroutineScope {
            val current = async {
                getOrLoadPages(
                    chapterId = chapterHolders[cid].chapter.id,
                    textConfig = tc, paint = p, screenHeightPx = sh,
                    topPadding = tp, bottomPadding = bp, firstPageTopPadding = firstPageTopPadding,
                )
            }
            val prev = if (cid > 0) async {
                getOrLoadPages(
                    chapterId = chapterHolders[cid - 1].chapter.id,
                    textConfig = tc, paint = p, screenHeightPx = sh,
                    topPadding = tp, bottomPadding = bp, firstPageTopPadding = firstPageTopPadding,
                )
            } else null

            current.await()
            prev?.await()

            if (cid + 1 < chapterHolders.size) {
                launch {
                    getOrLoadPages(
                        chapterId = chapterHolders[cid + 1].chapter.id,
                        textConfig = tc, paint = p, screenHeightPx = sh,
                        topPadding = tp, bottomPadding = bp, firstPageTopPadding = firstPageTopPadding,
                    )
                }
            }
        }
    }

    // ── 事件 ──

    var onEvent: ((ReaderEvent) -> Unit)? = null

    var selectedInfo: SelectionInfo? by mutableStateOf(null)
        private set

    fun updateSelectedInfo(info: SelectionInfo?) {
        selectedInfo = info
        onEvent?.invoke(ReaderEvent.SelectionChanged(info))
    }

    val totalChapters: Int get() = chapters.size

    var seekToIndex by mutableIntStateOf(-1)
    fun switchChapter(index: Int) {
        seekToIndex = index.coerceIn(0, chapters.lastIndex.coerceAtLeast(0))
    }

    fun initChapters(metaList: List<Chapter>, loader: ChapterContentLoader) {
        chapters = metaList
        contentLoader = loader
        chapterHolders.clear()
        chapterHolders.addAll(metaList.map { ChapterHolder(it) })
    }
}
