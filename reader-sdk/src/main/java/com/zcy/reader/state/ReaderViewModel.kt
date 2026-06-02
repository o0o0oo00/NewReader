package com.zcy.reader.state

import android.app.Application
import android.text.TextPaint
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.zcy.reader.config.ReaderConfig
import com.zcy.reader.config.ReaderTextConfig
import com.zcy.reader.engine.createTextLines
import com.zcy.reader.engine.splitChapter
import com.zcy.reader.model.ChapterContentLoader
import com.zcy.reader.model.ChapterMeta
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

    fun updateConfig(newConfig: ReaderConfig) {
        config = newConfig
        textLineCache.clear()  // 排版配置变了，清除排版缓存
    }

    // ── 弹窗 ──

    private var isShowSettings by mutableStateOf(false)
    fun toggleSettings() {
        isShowSettings = !isShowSettings
    }

    fun settingState() = isShowSettings

    // ── 章节管理 ──

    private var chapters: List<ChapterMeta> = emptyList()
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

    /** 加载状态 */
    var isLoading by mutableStateOf(false)
        private set

    fun initChapters(metaList: List<ChapterMeta>, loader: ChapterContentLoader) {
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
        textLineCache[cid]?.let {
            println("排版缓存命中：$cid")
            return it
        }

        // 文本缓存命中
        val text = contentCache[cid] ?: run {
            val loaded = contentLoader?.load(cid) ?: ""
            contentCache[cid] = loaded
            println("文本缓存未命中：$cid")
            loaded
        }

        // 排版
        val lines = createTextLines(text.splitChapter(), textConfig, paint)
        textLineCache[cid] = lines
        return lines
    }
}
