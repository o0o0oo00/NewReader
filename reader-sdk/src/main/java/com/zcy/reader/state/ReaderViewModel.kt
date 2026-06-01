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

    // ── 设置 ──

    var config: ReaderConfig by mutableStateOf(ReaderConfig())
        private set

    fun updateConfig(newConfig: ReaderConfig) {
        config = newConfig
        textLineCache.clear()  // 排版配置变了，清除排版缓存
    }

    // ── 弹窗 ──

    private var isShowSettings by mutableStateOf(false)
    fun toggleSettings() { isShowSettings = !isShowSettings }
    fun settingState() = isShowSettings

    // ── 章节管理 ──

    private var chapters: List<ChapterMeta> = emptyList()
    private var contentLoader: ChapterContentLoader? = null

    /** 文本缓存：chapterIndex → content */
    private val contentCache = mutableMapOf<Int, String>()

    /** 排版缓存：chapterIndex → TextLine[]（config 变更时清空） */
    private val textLineCache = mutableMapOf<Int, List<TextLine>>()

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
        chapterIndex: Int,
        textConfig: ReaderTextConfig,
        paint: TextPaint,
    ): List<TextLine> {
        val chapter = chapters.getOrNull(chapterIndex)
            ?: return emptyList()

        // 排版缓存命中
        textLineCache[chapterIndex]?.let { return it }

        // 文本缓存命中
        val text = contentCache[chapterIndex] ?: run {
            val loaded = contentLoader?.load(chapter.id) ?: ""
            contentCache[chapterIndex] = loaded
            loaded
        }

        // 排版
        val lines = createTextLines(text.splitChapter(), textConfig, paint)
        textLineCache[chapterIndex] = lines
        return lines
    }
}
