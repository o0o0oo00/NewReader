package com.zcy.reader.state

import com.zcy.reader.config.ReaderConfig
import com.zcy.reader.config.ReaderTextConfig
import com.zcy.reader.config.ReaderThemeType
import com.zcy.reader.config.ReadingMode
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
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
            val store = JsonFileReaderStateStore(dir.absolutePath)
            assertNull(store.loadSettings())
            assertNull(store.loadProgress("book-a"))
        } finally {
            dir.deleteRecursively()
        }
    }
}
