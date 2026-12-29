package com.zcy.reader.cache

import com.zcy.reader.model.ChapterContent
import com.zcy.reader.model.ParagraphComment
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class JsonFileChapterCacheTest {

    private val sampleContent = ChapterContent(
        content = "第一段\n第二段",
        paragraphComments = listOf(ParagraphComment(paragraphIndex = 1, myCount = 2, totalCount = 5, authorCommented = true)),
        commentedSentenceIndices = setOf(0, 3),
    )

    @Test
    fun putGetRoundTripPerBookAndChapter() = runBlocking {
        val dir = Files.createTempDirectory("newreader-chapter-cache").toFile()
        try {
            val cache = JsonFileChapterCache(dir.absolutePath)
            assertNull(cache.get("book-a", "http://example.com/ch/1?x=1&y=2"))

            cache.put("book-a", "http://example.com/ch/1?x=1&y=2", sampleContent, updatedAt = 1_700_000_000_000L)
            cache.put("book-a", "ch-2", ChapterContent("另一章"))
            cache.put("book-b", "ch-1", ChapterContent("另一本书"))

            val reopened = JsonFileChapterCache(dir.absolutePath)
            val hit = reopened.get("book-a", "http://example.com/ch/1?x=1&y=2")
            assertEquals(sampleContent, hit?.content)
            assertEquals(1_700_000_000_000L, hit?.updatedAt ?: 0L)
            assertEquals("另一章", reopened.get("book-a", "ch-2")?.content?.content.orEmpty())
            assertNull(reopened.get("book-a", "ch-2")?.updatedAt)
            assertEquals("另一本书", reopened.get("book-b", "ch-1")?.content?.content.orEmpty())

            reopened.clearBook("book-a")
            assertNull(reopened.get("book-a", "http://example.com/ch/1?x=1&y=2"))
            assertNull(reopened.get("book-a", "ch-2"))
            assertEquals("另一本书", reopened.get("book-b", "ch-1")?.content?.content.orEmpty())

            reopened.clearAll()
            assertFalse(dir.exists())
            assertNull(reopened.get("book-b", "ch-1"))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun corruptEntryIsTreatedAsMiss() = runBlocking {
        val dir = Files.createTempDirectory("newreader-chapter-cache-corrupt").toFile()
        try {
            val cache = JsonFileChapterCache(dir.absolutePath)
            cache.put("book-a", "ch-1", ChapterContent("正常"))
            val entry = dir.walkTopDown().first { it.isFile }
            entry.writeText("{ broken")
            assertNull(cache.get("book-a", "ch-1"))
        } finally {
            dir.deleteRecursively()
        }
    }
}
