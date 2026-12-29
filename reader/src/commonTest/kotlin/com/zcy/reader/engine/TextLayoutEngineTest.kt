package com.zcy.reader.engine

import androidx.compose.ui.unit.Density
import com.zcy.reader.config.ReaderTextConfig
import com.zcy.reader.model.ParagraphComment
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class TextLayoutEngineTest {

    private val density = Density(1f)
    private val config = ReaderTextConfig(fontSizeIndex = 0, paddingIndex = 0)

    private val measurer = FakeTextMeasurer()
    private val indent = "　　"

    @Test
    fun longTextPaginatesWithoutLosingLines() {
        val paragraph = "天地玄黄宇宙洪荒日月盈昃辰宿列张寒来暑往秋收冬藏闰余成岁律吕调阳云腾致雨露结为霜金生丽水玉出昆冈剑号巨阙珠称夜光果珍李柰菜重芥姜"
        val content = List(10) { paragraph }.joinToString("\n")

        val pages = layoutPages(
            content = content,
            textConfig = config,
            measurer = measurer,
            density = density,
            viewportWidthPx = 320,
            viewportHeightPx = 600,
            topPaddingPx = 44,
            firstPageTopPaddingPx = 52,
        )

        assertTrue(pages.size > 1, "content should span multiple pages")
        val allLines = pages.flatMap { it.lines }
        val expectedLines = 10 * measurer.lineCount(indent + paragraph, 15f, 296)
        assertEquals(expectedLines, allLines.size)
        assertEquals(pages.size, pages.first().pageCount)
        pages.forEachIndexed { index, page ->
            assertEquals(index, page.pageIndex)
            assertTrue(page.lines.isNotEmpty())
            page.lines.forEach { line ->
                assertTrue(line.top >= 0, "line top must be page-local")
                assertTrue(line.bottom <= 600, "line must stay inside viewport, was ${line.bottom}")
            }
        }
        assertEquals(104, pages.first().lines.first().top, "first page reserves top padding and title area")
        assertEquals(52, pages[1].lines.first().top, "later pages start below top padding only")
        assertEquals(0, pages.first().startLineGlobalIndex)
        for (i in 1 until pages.size) {
            assertEquals(pages[i - 1].endLineGlobalIndex + 1, pages[i].startLineGlobalIndex)
        }
        assertEquals(allLines.size - 1, pages.last().endLineGlobalIndex)
    }

    @Test
    fun nonLastLinesAreJustifiedToVisibleWidth() {
        val content = "一二三四五六七八九十".repeat(12)
        val pages = layoutPages(
            content = content,
            textConfig = config,
            measurer = measurer,
            density = density,
            viewportWidthPx = 320,
            viewportHeightPx = 600,
        )
        val lines = pages.flatMap { it.lines }
        val first = lines.first()
        assertTrue(!first.isParagraphLastLine)
        assertEquals(12f, first.chars.first().start, 0.01f)
        val pitches = first.chars.zipWithNext { a, b -> b.start - a.start }
        assertTrue(pitches.all { kotlin.math.abs(it - pitches.first()) < 0.001f }, "justification pitches must be uniform")
        val trailing = 308f - first.chars.last().end
        assertTrue(trailing in 0f..(pitches.first() + 0.001f), "last gap stays within one pitch, was $trailing")
        assertTrue(first.chars.zipWithNext().all { (a, b) -> b.start >= a.end })

        val last = lines.last()
        assertTrue(last.isParagraphLastLine)
        assertTrue(last.chars.last().end < 308f, "last line stays natural width")
    }

    @Test
    fun sentenceIndicesAndCommentsAreAttachedToCharacters() {
        val pages = layoutPages(
            content = "第一句。第二句！第三句？",
            textConfig = config,
            measurer = measurer,
            density = density,
            viewportWidthPx = 320,
            viewportHeightPx = 600,
            paragraphComments = listOf(ParagraphComment(paragraphIndex = 0, totalCount = 5)),
            commentedSentenceIndices = setOf(1),
        )
        val line = pages.single().lines.single()
        val marked = line.chars.filter { it.hasSentenceComment }
        assertEquals("第二句！", marked.joinToString("") { it.char })
        assertTrue(marked.all { it.sentenceIndex == 1 })
        assertTrue(line.chars.filter { it.char == "第" }.map { it.sentenceIndex } == listOf(0, 1, 2))

        val comment = assertNotNull(line.paragraphComment)
        assertEquals(5, comment.totalCount)
        val bubble = assertNotNull(line.bubbleRect)
        assertTrue(bubble.left >= 12f)
        assertTrue(bubble.right <= 308f + 0.01f)
    }

    @Test
    fun paragraphCommentLandsOnParagraphLastLineOnly() {
        val pages = layoutPages(
            content = "第一段。\n第二段内容较长需要换行显示的一点点文字，再多写一些让它跨越多行，这样才能验证段评落在最后一行。",
            textConfig = config,
            measurer = measurer,
            density = density,
            viewportWidthPx = 200,
            viewportHeightPx = 600,
            paragraphComments = listOf(ParagraphComment(paragraphIndex = 1, totalCount = 3)),
        )
        val lines = pages.flatMap { it.lines }
        val secondParagraphLines = lines.filter { it.paragraphIndex == 1 }
        assertTrue(secondParagraphLines.size > 1, "second paragraph should wrap across lines")
        val commented = lines.filter { it.paragraphComment != null }
        assertEquals(1, commented.size)
        assertEquals(1, commented.single().paragraphIndex)
        assertTrue(commented.single().isParagraphLastLine)
    }

    @Test
    fun surrogatePairLineStaysWholeAndStillCountsSentences() {
        val pages = layoutPages(
            content = "你好😀世界。下一句。",
            textConfig = config,
            measurer = measurer,
            density = density,
            viewportWidthPx = 320,
            viewportHeightPx = 600,
            commentedSentenceIndices = setOf(1),
        )
        val line = pages.single().lines.single()
        assertEquals(1, line.chars.size)
        assertEquals("　　你好😀世界。下一句。", line.chars.single().char)
        assertEquals(0, line.chars.single().sentenceIndex)
        assertTrue(!line.chars.single().hasSentenceComment)
    }

    @Test
    fun blankContentProducesNoPages() {
        val pages = layoutPages(
            content = "\n  \n",
            textConfig = config,
            measurer = measurer,
            density = density,
            viewportWidthPx = 320,
            viewportHeightPx = 600,
        )
        assertTrue(pages.isEmpty())
    }

    @Test
    fun lineSpacingLevelChangesLinePitch() {
        val content = "一二三四五六七八九十".repeat(10)
        fun pitch(level: com.zcy.reader.config.ReaderLineSpacing): Int {
            val pages = layoutPages(
                content = content,
                textConfig = config.copy(lineSpacingLevel = level),
                measurer = measurer,
                density = density,
                viewportWidthPx = 320,
                viewportHeightPx = 2000,
            )
            val lines = pages.flatMap { it.lines }
            return lines[1].top - lines[0].top
        }

        val compact = pitch(com.zcy.reader.config.ReaderLineSpacing.COMPACT)
        val normal = pitch(com.zcy.reader.config.ReaderLineSpacing.NORMAL)
        val relaxed = pitch(com.zcy.reader.config.ReaderLineSpacing.RELAXED)
        assertTrue(compact < normal, "compact pitch $compact should be less than normal $normal")
        assertTrue(relaxed > normal, "relaxed pitch $relaxed should be greater than normal $normal")
    }

    private class FakeTextMeasurer : TextMeasurer {
        private var textSize = 0f

        fun lineCount(text: String, textSize: Float, maxWidth: Int): Int {
            val perLine = (maxWidth / (textSize * CHAR_RATIO)).toInt().coerceAtLeast(1)
            return (text.length + perLine - 1) / perLine
        }

        override fun measure(
            text: String,
            textSize: Float,
            maxWidth: Int,
            letterSpacing: Float,
            fontFamily: com.zcy.reader.config.ReaderFontFamily,
        ): TextMeasureResult {
            this.textSize = textSize
            val charWidth = textSize * CHAR_RATIO
            val perLine = (maxWidth / charWidth).toInt().coerceAtLeast(1)
            val lines = lineCount(text, textSize, maxWidth)
            val lineHeight = (textSize * 1.4f).roundToInt()
            return TextMeasureResult(
                lineCount = lines,
                lineStarts = IntArray(lines) { it * perLine },
                lineEnds = IntArray(lines) { minOf((it + 1) * perLine, text.length) },
                lineTops = IntArray(lines) { it * lineHeight },
                lineBottoms = IntArray(lines) { (it + 1) * lineHeight },
                lineLefts = FloatArray(lines),
                lineRights = FloatArray(lines) { (minOf((it + 1) * perLine, text.length) - it * perLine) * charWidth },
                height = lines * lineHeight,
            )
        }

        override fun measureChar(c: Char, fontFamily: com.zcy.reader.config.ReaderFontFamily): Float =
            textSize * CHAR_RATIO

        private companion object {
            const val CHAR_RATIO = 0.5f
        }
    }
}
