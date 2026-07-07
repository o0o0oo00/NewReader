package com.zcy.reader.state

import android.app.Application
import android.text.TextPaint
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.zcy.reader.config.ReaderConfig
import com.zcy.reader.config.ReaderTextConfig
import com.zcy.reader.config.SelectionInfo
import com.zcy.reader.engine.AndroidScreenInfoProvider
import com.zcy.reader.engine.AndroidTextMeasurer
import com.zcy.reader.engine.PageInfo
import com.zcy.reader.engine.PageSplitEngine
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

/** 单个章节的可观察状态包装 */
class ChapterHolder(val chapter: Chapter) {
    /** emptyList = 未加载；非空 = 已加载。仅由 getOrLoadPages 写入。 */
    var pages: List<PageInfo> by mutableStateOf(emptyList())
}

/**
 * 阅读器 ViewModel
 * - 管理用户设置
 * - 管理章节内容缓存（文字 + 排版结果）
 */
class ReaderViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        /** 最多缓存最近 10 章的排版结果 */
        private const val MAX_CACHE = 10
    }

    // ── 设置 ──

    var config: ReaderConfig by mutableStateOf(ReaderConfig())
        private set

    // ── 布局参数（由 ReaderContent 每帧同步，reader 内部读取） ──

    var layoutTextConfig: ReaderTextConfig? = null
    var layoutPaint: TextPaint? = null
    var layoutScreenHeightPx: Int = 0

    fun setLayoutParams(textConfig: ReaderTextConfig, paint: TextPaint, screenHeightPx: Int) {
        layoutTextConfig = textConfig
        layoutPaint = paint
        layoutScreenHeightPx = screenHeightPx
    }

    /** 屏幕信息提供者 */
    private val screenInfo: ScreenInfoProvider = AndroidScreenInfoProvider(application)

    /** 字符宽度测量器（带缓存，复用实例） */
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
        // 只有真正影响排版的参数变更时才清除缓存、重建测量器
        if (oldConfig.textConfig != newConfig.textConfig || oldConfig.fontFamily != newConfig.fontFamily) {
            for (holder in chapterHolders) {
                holder.pages = emptyList()
            }
            textMeasurer = null
        }
    }

    // ── 弹窗 ──

    private var isShowSettings by mutableStateOf(false)
    fun toggleSettings() {
        isShowSettings = !isShowSettings
    }

    fun settingState() = isShowSettings

    // ── 工具栏 ──

    var showBars by mutableStateOf(true)
        private set
    fun toggleBars() {
        showBars = !showBars
    }

    // ── 章节管理 ──

    private var chapters: List<Chapter> = emptyList()
    private var contentLoader: ChapterContentLoader? = null

    /** 章节可观察状态（渲染层直接订阅此列表即可获得 UI 更新） */
    val chapterHolders = mutableStateListOf<ChapterHolder>()

    /** 文本 LRU 缓存：章节 id → 正文 */
    private val contentCache = object : LinkedHashMap<String, String>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
            size > MAX_CACHE
    }

    /** 获取缓存中的分页结果（不触发加载）。从 chapterHolders 读取。 */
    fun getCachedPages(chapterId: String): List<PageInfo>? {
        val idx = chapterHolders.indexOfFirst { it.chapter.id == chapterId }
        if (idx < 0) return null
        val pages = chapterHolders[idx].pages
        return pages.ifEmpty { null }
    }

    /**
     * 获取指定章节的分页结果。
     * 缓存命中直接返回；否则走 加载正文→排版→分页 链路并缓存。
     * 竖滑和横滑两模式共享此入口。
     */
    suspend fun getOrLoadPages(
        chapterId: String,
        textConfig: ReaderTextConfig,
        paint: TextPaint,
        screenHeightPx: Int,
        topPadding: Int = 0,
        bottomPadding: Int = 0,
        firstPageTopPadding: Int = 0,
    ): List<PageInfo> {
        // 找 holder（同时提供 chapter 元数据）
        val idx = chapterHolders.indexOfFirst { it.chapter.id == chapterId }
        if (idx < 0) return emptyList()
        val holder = chapterHolders[idx]

        // 缓存命中
        if (holder.pages.isNotEmpty()) {
            println("⌲ getOrLoadPages: chapterId=$chapterId → HIT (${holder.pages.size} pages)")
            return holder.pages
        }
        println("⌲ getOrLoadPages: chapterId=$chapterId → MISS, loading...")

        // ── 加载正文（命中 contentCache 则跳过网络） ──
        val content: String
        val contentFromCache = contentCache[chapterId]
        if (contentFromCache != null) {
            content = contentFromCache
            println("  contentCache HIT (${content.length} chars)")
        } else {
            println("  contentCache MISS → contentLoader.load start")
            val loaded = contentLoader?.load(chapterId)
            val c = loaded?.content ?: ""
            contentCache[chapterId] = c
            content = c
            println("  contentLoader.load done → ${content.length} chars")
        }

        // ── 排版 ──
        val measurer = getTextMeasurer(paint)
        println("  createTextLines start (${content.length} chars)")
        val lines = createTextLines(
            content.splitChapter(), textConfig, screenInfo, measurer,
            paragraphCommentInfo = holder.chapter.paragraphCommentInfo ?: emptyList(),
            commentedSentenceIndices = holder.chapter.commentedSentenceIndices ?: emptySet(),
        )
        println("  createTextLines → ${lines.size} lines")

        // ── 分页 ──
        val pages = PageSplitEngine.splitToPages(
            lines, screenHeightPx,
            topPadding, bottomPadding, firstPageTopPadding
        )
        println("  splitToPages → ${pages.size} pages")

        // ── 写入可观察状态 → 自动触发 UI 重组 ──
        holder.pages = pages
        println("  chapterHolders[$idx].pages = ${pages.size} → recomposition triggered")
        return pages
    }

    /** 非挂起：查询分页缓存中是否有该章节的数据 */
    fun getCachedTextLines(chapterId: String): List<TextLine>? {
        val idx = chapterHolders.indexOfFirst { it.chapter.id == chapterId }
        if (idx < 0) return null
        return chapterHolders[idx].pages.firstOrNull()?.lines
    }

    /**
     * 统一加载入口：加载第 [cid] 章及其相邻章节。
     *
     * - 当前章：等待加载完成
     * - 上一章：等待加载完成（与当前章并行）
     * - 下一章：异步预加载（fire-and-forget）
     *
     * 布局参数（textConfig/paint/screenHeightPx）从 ViewModel 存储字段读取，
     * 由 ReaderContent 通过 setLayoutParams() 每帧同步。
     */
    suspend fun loadChapterNeighborhood(
        cid: Int,
        topPadding: Int = 0,
        bottomPadding: Int = 0,
        firstPageTopPadding: Int = 0,
    ) {
        if (cid !in chapterHolders.indices) return
        val tc = layoutTextConfig ?: return
        val p = layoutPaint ?: return
        val sh = layoutScreenHeightPx

        coroutineScope {
                val current = async {
                getOrLoadPages(
                    chapterId = chapterHolders[cid].chapter.id,
                    textConfig = tc, paint = p, screenHeightPx = sh,
                    topPadding = topPadding, bottomPadding = bottomPadding, firstPageTopPadding = firstPageTopPadding,
                )
            }
            val prev = if (cid > 0) async {
                getOrLoadPages(
                    chapterId = chapterHolders[cid - 1].chapter.id,
                    textConfig = tc, paint = p, screenHeightPx = sh,
                    topPadding = topPadding, bottomPadding = bottomPadding, firstPageTopPadding = firstPageTopPadding,
                )
            } else null

            println("⌲ loadChapterNeighborhood: cid=$cid current+prev loading...")
            val currentPages = current.await()
            println("  current[$cid]: ${currentPages.size} pages ready")
            if (prev != null) {
                val prevPages = prev.await()
                println("  prev[${cid - 1}]: ${prevPages.size} pages ready")
            }

            // 下一章异步预加载
            if (cid + 1 < chapterHolders.size) {
                launch {
                    val nextPages = getOrLoadPages(
                        chapterId = chapterHolders[cid + 1].chapter.id,
                        textConfig = tc, paint = p, screenHeightPx = sh,
                        topPadding = topPadding, bottomPadding = bottomPadding, firstPageTopPadding = firstPageTopPadding,
                    )
                    println("  next[${cid + 1}]: ${nextPages.size} pages preloaded")
                }
            }
        }
    }

    /** 统一事件回调（由主工程设置） */
    var onEvent: ((ReaderEvent) -> Unit)? = null

    /** 当前选中的段落/句子信息 */
    var selectedInfo: SelectionInfo? by mutableStateOf(null)
        private set

    fun updateSelectedInfo(info: SelectionInfo?) {
        selectedInfo = info
        onEvent?.invoke(ReaderEvent.SelectionChanged(info))
    }

    /** 当前章节索引（用于 SeekBar 跳转） */
    var currentChapterIndex by mutableIntStateOf(0)
        private set

    /** 当前章节标题，由 ReaderScreen 滚动时更新，供模板 topBar 使用 */
    var currentChapterTitle: String by mutableStateOf("")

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
