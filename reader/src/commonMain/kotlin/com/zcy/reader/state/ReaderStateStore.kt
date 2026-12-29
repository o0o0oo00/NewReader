package com.zcy.reader.state

import com.zcy.reader.config.ReaderConfig
import com.zcy.reader.model.ReaderBookmark
import kotlinx.serialization.Serializable

/** 某本书的阅读位置。 */
@Serializable
data class ReaderProgress(
    val chapterIndex: Int = 0,
    val pageIndex: Int = 0,
)

/**
 * 阅读设置与阅读进度的持久化契约。
 *
 * 设置是全局的；进度按 bookId 隔离。宿主可实现此接口接入数据库或云端，
 * 也可以直接使用内置的 [JsonFileReaderStateStore] 或 [InMemoryReaderStateStore]。
 */
interface ReaderStateStore {
    suspend fun loadSettings(): ReaderConfig?

    suspend fun saveSettings(config: ReaderConfig)

    suspend fun loadProgress(bookId: String): ReaderProgress?

    suspend fun saveProgress(bookId: String, progress: ReaderProgress)

    suspend fun loadBookmarks(bookId: String): List<ReaderBookmark> = emptyList()

    suspend fun saveBookmarks(bookId: String, bookmarks: List<ReaderBookmark>) {}
}

/** 仅内存保存的实现，适合测试、预览或不需要持久化的宿主。 */
class InMemoryReaderStateStore : ReaderStateStore {
    private var settings: ReaderConfig? = null
    private val progress = mutableMapOf<String, ReaderProgress>()
    private val bookmarks = mutableMapOf<String, List<ReaderBookmark>>()

    override suspend fun loadSettings(): ReaderConfig? = settings

    override suspend fun saveSettings(config: ReaderConfig) {
        settings = config
    }

    override suspend fun loadProgress(bookId: String): ReaderProgress? = progress[bookId]

    override suspend fun saveProgress(bookId: String, progress: ReaderProgress) {
        this.progress[bookId] = progress
    }

    override suspend fun loadBookmarks(bookId: String): List<ReaderBookmark> = bookmarks[bookId].orEmpty()

    override suspend fun saveBookmarks(bookId: String, bookmarks: List<ReaderBookmark>) {
        if (bookmarks.isEmpty()) this.bookmarks.remove(bookId) else this.bookmarks[bookId] = bookmarks
    }
}
