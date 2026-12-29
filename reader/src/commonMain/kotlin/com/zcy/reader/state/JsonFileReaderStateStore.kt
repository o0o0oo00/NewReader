package com.zcy.reader.state

import com.zcy.reader.config.ReaderConfig
import com.zcy.reader.model.ReaderBookmark
import com.zcy.reader.platform.readTextFile
import com.zcy.reader.platform.writeTextFile
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * 默认的跨平台文件存储：在 [directory] 下保存 `settings.json`、`progress.json` 与 `bookmarks.json`。
 * 所有读写串行执行，避免快速连续保存时互相覆盖；文件损坏或字段缺失时回退到默认值。
 */
class JsonFileReaderStateStore(
    private val directory: String,
    private val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    },
) : ReaderStateStore {

    private val settingsPath: String = "$directory/settings.json"
    private val progressPath: String = "$directory/progress.json"
    private val bookmarksPath: String = "$directory/bookmarks.json"
    private val mutex = Mutex()

    override suspend fun loadSettings(): ReaderConfig? = mutex.withLock {
        val text = runCatching { readTextFile(settingsPath) }.getOrNull() ?: return@withLock null
        runCatching { json.decodeFromString(ReaderConfig.serializer(), text) }.getOrNull()
    }

    override suspend fun saveSettings(config: ReaderConfig) = mutex.withLock {
        writeTextFile(settingsPath, json.encodeToString(ReaderConfig.serializer(), config))
    }

    override suspend fun loadProgress(bookId: String): ReaderProgress? = mutex.withLock {
        readProgressFile()[bookId]
    }

    override suspend fun saveProgress(bookId: String, progress: ReaderProgress) = mutex.withLock {
        val books = readProgressFile().toMutableMap()
        books[bookId] = progress
        writeTextFile(
            progressPath,
            json.encodeToString(ProgressFile.serializer(), ProgressFile(books)),
        )
    }

    override suspend fun loadBookmarks(bookId: String): List<ReaderBookmark> = mutex.withLock {
        readBookmarksFile()[bookId].orEmpty()
    }

    override suspend fun saveBookmarks(bookId: String, bookmarks: List<ReaderBookmark>) = mutex.withLock {
        val books = readBookmarksFile().toMutableMap()
        if (bookmarks.isEmpty()) books.remove(bookId) else books[bookId] = bookmarks
        writeTextFile(
            bookmarksPath,
            json.encodeToString(BookmarksFile.serializer(), BookmarksFile(books)),
        )
    }

    private suspend fun readProgressFile(): Map<String, ReaderProgress> {
        val text = runCatching { readTextFile(progressPath) }.getOrNull() ?: return emptyMap()
        return runCatching {
            json.decodeFromString(ProgressFile.serializer(), text).books
        }.getOrDefault(emptyMap())
    }

    private suspend fun readBookmarksFile(): Map<String, List<ReaderBookmark>> {
        val text = runCatching { readTextFile(bookmarksPath) }.getOrNull() ?: return emptyMap()
        return runCatching {
            json.decodeFromString(BookmarksFile.serializer(), text).books
        }.getOrDefault(emptyMap())
    }

    @Serializable
    private data class ProgressFile(
        val books: Map<String, ReaderProgress> = emptyMap(),
    )

    @Serializable
    private data class BookmarksFile(
        val books: Map<String, List<ReaderBookmark>> = emptyMap(),
    )
}
