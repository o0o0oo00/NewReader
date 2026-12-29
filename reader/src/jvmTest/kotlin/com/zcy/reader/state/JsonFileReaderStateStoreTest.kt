package com.zcy.reader.state

import com.zcy.reader.config.ReaderConfig
import com.zcy.reader.config.ReaderTextConfig
import com.zcy.reader.config.ReaderThemeType
import com.zcy.reader.config.ReadingMode
import com.zcy.reader.model.ReaderBookmark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class JsonFileReaderStateStoreTest {

    @Test
    fun settingsAndPerBookProgressRoundTrip() = runBlocking {
        val dir = Files.createTempDirectory("newreader-store-test").toFile()
        try {
            val store = JsonFileReaderStateStore(dir.absolutePath)
            assertNull(store.loadSettings())
            assertNull(store.loadProgress("book-a"))

            val config = ReaderConfig(
                theme = ReaderThemeType.DARK,
                brightness = 0.6f,
                textConfig = ReaderTextConfig(fontSizeIndex = 8, paddingIndex = 3),
                readingMode = ReadingMode.HORIZONTAL_PAGE,
            )
            store.saveSettings(config)
            store.saveProgress("book-a", ReaderProgress(chapterIndex = 3, pageIndex = 2))
            store.saveProgress("book-b", ReaderProgress(chapterIndex = 1, pageIndex = 0))

            val reopened = JsonFileReaderStateStore(dir.absolutePath)
            assertEquals(config, reopened.loadSettings())
            assertEquals(ReaderProgress(3, 2), reopened.loadProgress("book-a"))
            assertEquals(ReaderProgress(1, 0), reopened.loadProgress("book-b"))
            assertNull(reopened.loadProgress("book-c"))
            assertTrue(File(dir, "settings.json").isFile)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun corruptFilesFallBackToDefaults() = runBlocking {
        val dir = Files.createTempDirectory("newreader-store-corrupt").toFile()
        try {
            File(dir, "settings.json").writeText("{ not json")
            File(dir, "progress.json").writeText("broken")
            File(dir, "bookmarks.json").writeText("broken")
            val store = JsonFileReaderStateStore(dir.absolutePath)
            assertNull(store.loadSettings())
            assertNull(store.loadProgress("book-a"))
            assertTrue(store.loadBookmarks("book-a").isEmpty())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun bookmarksRoundTripAndClear() = runBlocking {
        val dir = Files.createTempDirectory("newreader-bookmarks-test").toFile()
        try {
            val store = JsonFileReaderStateStore(dir.absolutePath)
            assertTrue(store.loadBookmarks("book-a").isEmpty())

            val bookmarks = listOf(
                ReaderBookmark(0, "第一章", 2, "桃花源记摘录"),
                ReaderBookmark(3, "第四章", 0, "爱莲说摘录"),
            )
            store.saveBookmarks("book-a", bookmarks)
            store.saveBookmarks("book-b", listOf(ReaderBookmark(1, "第二章", 1, "另一本")))

            val reopened = JsonFileReaderStateStore(dir.absolutePath)
            assertEquals(bookmarks, reopened.loadBookmarks("book-a"))
            assertEquals(1, reopened.loadBookmarks("book-b").size)

            store.saveBookmarks("book-a", emptyList())
            assertTrue(reopened.loadBookmarks("book-a").isEmpty())
            assertEquals(1, reopened.loadBookmarks("book-b").size)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun concurrentSavesStayValid() = runBlocking {
        val dir = Files.createTempDirectory("newreader-concurrency-test").toFile()
        try {
            val store = JsonFileReaderStateStore(dir.absolutePath)
            coroutineScope {
                repeat(24) { i ->
                    launch(Dispatchers.Default) {
                        store.saveSettings(ReaderConfig(brightness = 0.05f + i * 0.01f))
                        store.saveProgress("book", ReaderProgress(chapterIndex = i % 4, pageIndex = i))
                        store.saveBookmarks("book", listOf(ReaderBookmark(i % 4, "t$i", i, "e$i")))
                        store.loadProgress("book")
                    }
                }
            }
            val reopened = JsonFileReaderStateStore(dir.absolutePath)
            assertNotNull(reopened.loadSettings())
            assertNotNull(reopened.loadProgress("book"))
            assertEquals(1, reopened.loadBookmarks("book").size)
            assertEquals(1, File(dir, "progress.json").listFiles()?.size ?: 1)
        } finally {
            dir.deleteRecursively()
        }
    }
}
