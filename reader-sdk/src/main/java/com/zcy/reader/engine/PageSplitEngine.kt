package com.zcy.reader.engine

import com.zcy.reader.model.TextLine
import kotlin.math.max

data class PageInfo(
    val lines: List<TextLine>,
    val pageIndex: Int,
    val pageCount: Int,
    val startLineGlobalIndex: Int,
    val endLineGlobalIndex: Int,
)

object PageSplitEngine {

    fun splitToPages(
        allLines: List<TextLine>,
        screenHeightPx: Int,
        topPadding: Int = 0,
        bottomPadding: Int = 0,
    ): List<PageInfo> {
        if (allLines.isEmpty()) return emptyList()

        val contentHeight = max(0, screenHeightPx - topPadding - bottomPadding)
        val lineHeights = allLines.map { it.bottom - it.top }

        data class PageAccumulator(
            val lineIndices: MutableList<Int> = mutableListOf(),
            var startIndex: Int = -1,
            var endIndex: Int = -1
        )

        val pages = mutableListOf<PageAccumulator>()
        var currentPage = PageAccumulator()
        var currentPageHeight = 0

        for ((idx, line) in allLines.withIndex()) {
            val lineHeight = lineHeights[idx]

            if (currentPage.lineIndices.isEmpty()) {
                currentPage.startIndex = idx
                currentPage.lineIndices.add(idx)
                currentPageHeight = lineHeight
                continue
            }

            if (currentPageHeight + lineHeight <= contentHeight) {
                currentPage.lineIndices.add(idx)
                currentPageHeight += lineHeight
            } else {
                currentPage.endIndex = idx - 1
                pages.add(currentPage)

                currentPage = PageAccumulator()
                currentPage.startIndex = idx
                currentPage.lineIndices.add(idx)
                currentPageHeight = lineHeight
            }
        }

        if (currentPage.lineIndices.isNotEmpty()) {
            currentPage.endIndex = allLines.lastIndex
            pages.add(currentPage)
        }

        val totalPages = pages.size
        return pages.mapIndexed { pageIdx, acc ->
            val pageLines = acc.lineIndices.map { allLines[it] }
            val offset = pageLines.first().top
            val adjustedLines = pageLines.map { line ->
                line.copy(
                    top = line.top - offset,
                    bottom = line.bottom - offset,
                    baseLine = line.baseLine - offset
                )
            }

            PageInfo(
                lines = adjustedLines,
                pageIndex = pageIdx,
                pageCount = totalPages,
                startLineGlobalIndex = acc.startIndex,
                endLineGlobalIndex = acc.endIndex
            )
        }
    }
}
