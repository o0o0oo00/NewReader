package com.zcy.reader.state

import android.app.Application
import android.text.TextPaint
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.zcy.reader.config.ReaderConfig
import com.zcy.reader.config.ReaderEvent
import com.zcy.reader.config.ReaderTextConfig
import com.zcy.reader.config.SelectionInfo
import com.zcy.reader.engine.AndroidScreenInfoProvider
import com.zcy.reader.engine.AndroidTextMeasurer
import com.zcy.reader.engine.ScreenInfoProvider
import com.zcy.reader.engine.createTextLines
import com.zcy.reader.engine.splitChapter
import com.zcy.reader.model.Chapter
import com.zcy.reader.model.ChapterContentLoader
import com.zcy.reader.model.TextLine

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

    /** 非挂起：查询排版缓存中是否有该章节的数据 */
    fun getCachedTextLines(chapterId: String): List<TextLine>? = textLineCache[chapterId]

    fun updateConfig(newConfig: ReaderConfig) {
        config = newConfig
        textLineCache.clear()  // 排版配置变了，清除排版缓存
        textMeasurer = null    // 字号可能变了，重建测量器
    }

    // ── 弹窗 ──

    private var isShowSettings by mutableStateOf(false)
    fun toggleSettings() {
        isShowSettings = !isShowSettings
    }

    fun settingState() = isShowSettings

    // ── 章节管理 ──

    private var chapters: List<Chapter> = emptyList()
    private var contentLoader: ChapterContentLoader? = null

    /** 文本 LRU 缓存：章节 id → 正文 */
    private val contentCache = object : LinkedHashMap<String, String>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
            size > MAX_CACHE
    }

    /** 排版 LRU 缓存：章节 id → TextLine[]（config 变更时清空） */
    private val textLineCache = object : LinkedHashMap<String, List<TextLine>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<TextLine>>?): Boolean =
            size > MAX_CACHE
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

    val totalChapters: Int get() = chapters.size

    fun switchChapter(index: Int) {
        currentChapterIndex = index.coerceIn(0, chapters.lastIndex.coerceAtLeast(0))
    }

    fun initChapters(metaList: List<Chapter>, loader: ChapterContentLoader) {
        chapters = metaList
        contentLoader = loader
    }

    /**
     * 获取指定章节的排版结果。
     * 命中缓存直接返回，否则异步加载 + 排版后缓存。
     * 线程安全（从协程调用）。
     */
    suspend fun getOrLoadTextLines(
        chapterId: String,
        textConfig: ReaderTextConfig,
        paint: TextPaint,
    ): List<TextLine> {
        val chapter = chapters.firstOrNull { it.id == chapterId }
            ?: return emptyList()

        // 排版缓存命中
        val cid = chapter.id
        val textLines = textLineCache[cid]
        if (textLines != null) {
            println("排版缓存命中：$cid")
            return textLines
        }else {
            println("排版缓存未命中：$cid")
        }

        // 文本缓存命中
        var content = contentCache[cid]

        if (content == null) {
            val loaded = contentLoader?.load(cid)
            val c = loaded?.content ?: ""
            contentCache[cid] = c
            content = c
            println("文本缓存未命中：$cid")
        } else {
            println("文本缓存命中：$cid")
        }

        // 排版（带上段评/句评数据）
        val chapterObj = chapters.firstOrNull { it.id == cid }
        val measurer = getTextMeasurer(paint)
        val lines = createTextLines(
            content.splitChapter(), textConfig, screenInfo, measurer,
            paragraphCommentInfo = chapterObj?.paragraphCommentInfo ?: emptyList(),
            commentedSentenceIndices = chapterObj?.commentedSentenceIndices ?: emptySet(),
        )
        textLineCache[cid] = lines
        return lines
    }
}
