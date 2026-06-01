package com.zcy.reader.state

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zcy.reader.config.ReaderConfig
import com.zcy.reader.config.ReaderTextConfig
import com.zcy.reader.model.ChapterContentLoader
import com.zcy.reader.model.ChapterMeta
import kotlinx.coroutines.launch

/**
 * 阅读器 ViewModel
 * - 管理用户设置
 * - 管理章节加载 & 预缓存
 */
class ReaderViewModel(application: Application) : AndroidViewModel(application) {

    // ── 设置 ──

    var config: ReaderConfig by mutableStateOf(ReaderConfig())
        private set

    val textConfig: ReaderTextConfig get() = config.textConfig

    fun updateConfig(newConfig: ReaderConfig) { config = newConfig }

    // ── 弹窗 ──

    private var isShowSettings by mutableStateOf(false)
    fun toggleSettings() { isShowSettings = !isShowSettings }
    fun settingState() = isShowSettings

    // ── 章节管理 ──

    private var chapters: List<ChapterMeta> = emptyList()
    private var contentLoader: ChapterContentLoader? = null

    /** LRU 文本缓存，保留最近 N 章 */
    private val contentCache = LinkedHashMap<String, String>(16, 0.75f, true)

    /** 当前章节索引 */
    var currentChapterIndex by mutableStateOf(0)
        private set

    /** 当前章节正文 */
    var currentContent by mutableStateOf<String?>(null)
        private set

    /** 加载状态 */
    var isLoading by mutableStateOf(false)
        private set

    /** 预加载半径，即当前章前后各预加载几章 */
    private var preloadRadius = 2

    /**
     * 初始化章节列表
     */
    fun initChapters(metaList: List<ChapterMeta>, loader: ChapterContentLoader) {
        chapters = metaList
        contentLoader = loader
        if (metaList.isNotEmpty()) {
            loadChapter(0)
        }
    }

    /**
     * 切换到指定章节
     */
    fun switchChapter(index: Int) {
        val safeIdx = index.coerceIn(chapters.indices)
        if (safeIdx == currentChapterIndex) return
        currentChapterIndex = safeIdx
        loadChapter(safeIdx)
    }

    /**
     * 加载单章：cache 命中直接读，否则异步加载
     */
    private fun loadChapter(index: Int) {
        val meta = chapters.getOrNull(index) ?: return
        val cached = contentCache[meta.id]
        if (cached != null) {
            currentContent = cached
            preloadAdjacent(index)
            return
        }
        isLoading = true
        viewModelScope.launch {
            try {
                val content = contentLoader?.load(meta.id) ?: ""
                contentCache[meta.id] = content
                currentContent = content
                isLoading = false
                // 加载完成后预取邻近章节文本
                preloadAdjacent(index)
            } catch (e: Exception) {
                isLoading = false
                currentContent = null
            }
        }
    }

    /**
     * 异步预加载邻近 ±preloadRadius 章节（仅缓存文本，不做排版）
     */
    private fun preloadAdjacent(centerIndex: Int) {
        val loader = contentLoader ?: return
        val start = (centerIndex - preloadRadius).coerceAtLeast(0)
        val end = (centerIndex + preloadRadius).coerceAtMost(chapters.lastIndex)
        viewModelScope.launch {
            for (i in start..end) {
                val meta = chapters[i] ?: continue
                if (meta.id !in contentCache) {
                    try {
                        contentCache[meta.id] = loader.load(meta.id)
                    } catch (_: Exception) { /* 预加载失败不影响主流程 */ }
                }
            }
        }
    }
}
