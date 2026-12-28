package com.zcy.reader.state

import com.zcy.reader.config.ReaderConfig
import com.zcy.reader.platform.readTextFile
import com.zcy.reader.platform.writeTextFile
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * 默认的跨平台文件存储：在 [directory] 下保存 `settings.json` 与 `progress.json`。
 * 文件损坏或字段缺失时回退到默认值，不影响阅读。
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

    override suspend fun loadSettings(): ReaderConfig? {
        val text = readTextFile(settingsPath) ?: return null
        return runCatching { json.decodeFromString(ReaderConfig.serializer(), text) }.getOrNull()
    }

    override suspend fun saveSettings(config: ReaderConfig) {
        writeTextFile(settingsPath, json.encodeToString(ReaderConfig.serializer(), config))
    }

    override suspend fun loadProgress(bookId: String): ReaderProgress? =
        readProgressFile()[bookId]

    override suspend fun saveProgress(bookId: String, progress: ReaderProgress) {
        val books = readProgressFile().toMutableMap()
        books[bookId] = progress
        writeTextFile(
            progressPath,
            json.encodeToString(ProgressFile.serializer(), ProgressFile(books)),
        )
    }

    private suspend fun readProgressFile(): Map<String, ReaderProgress> {
        val text = readTextFile(progressPath) ?: return emptyMap()
        return runCatching {
            json.decodeFromString(ProgressFile.serializer(), text).books
        }.getOrDefault(emptyMap())
    }

    @Serializable
    private data class ProgressFile(
        val books: Map<String, ReaderProgress> = emptyMap(),
    )
}
