package com.zcy.reader.engine

import com.zcy.reader.model.TextLine
import kotlin.math.max

data class PageInfo(
    val lines: List<TextLine>,
    val pageIndex: Int,
    val pageCount: Int,
    val startLineGlobalIndex: Int,
    val endLineGlobalIndex: Int,
) {
    companion object {
        fun newEmpty(): PageInfo {
            return PageInfo(emptyList(), 0, 0, 0, 0)
        }
    }
}

object PageSplitEngine {

    fun splitToPages(
        allLines: List<TextLine>,
        screenHeightPx: Int,
        topPadding: Int = 0,
        bottomPadding: Int = 0,
        firstPageTopPadding: Int = 0,  // 第一页顶部为标题预留的空间（px）
    ): List<PageInfo> {
        if (allLines.isEmpty()) return emptyList()

        val contentHeight = max(0, screenHeightPx - topPadding - bottomPadding)
        val lineHeights = allLines.map { it.bottom - it.top }

        data class PageAccumulator(
            val lineIndices: MutableList<Int> = mutableListOf(),
            var startIndex: Int = -1,
            var endIndex: Int = -1,
            var isFirstPage: Boolean = true,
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

            // 第一页用减去标题高度后的可用空间
            val availableHeight = if (currentPage.isFirstPage) {
                contentHeight - firstPageTopPadding
            } else contentHeight

            if (currentPageHeight + lineHeight <= availableHeight) {
                currentPage.lineIndices.add(idx)
                currentPageHeight += lineHeight
            } else {
                currentPage.endIndex = idx - 1
                pages.add(currentPage)

                currentPage = PageAccumulator(isFirstPage = false)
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
