package com.zcy.reader.engine

import com.zcy.reader.model.TextLine
import kotlin.math.max

/**
 * 将文本行列表按屏幕高度分页（横滑模式使用）
 */
data class PageInfo(
    val lines: List<TextLine>,
    val pageIndex: Int,
    val pageCount: Int,
    val startLineGlobalIndex: Int,
    val endLineGlobalIndex: Int,
)

object PageSplitEngine {

    /**
     * 将连续的行列表按屏幕高度拆分成多页
     *
     * @param allLines 所有原始行（按阅读顺序，从上到下）
     * @param screenHeightPx 屏幕总高度（px）
     * @param topPadding 页面顶部预留空白（px），例如状态栏/标题栏高度
     * @param bottomPadding 页面底部预留空白（px），例如导航栏高度
     * @return 页面信息列表，每页包含坐标重置后的行、页索引、总页数、全局行索引范围
     */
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

        // ── 修复：不再用 lineHeight 重新堆叠，而是整体偏移 ──
        // 每页以该页第一行的原始 top 为基准，所有坐标减去这个偏移值
        // 这样保留原始排版的一切细节（段落间距、基线位置、字符位置）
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
