package com.zcy.reader.engine

import com.zcy.reader.model.TextLine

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

    fun splitToPages(
        allLines: List<TextLine>,
        screenHeightPx: Int,
        topPadding: Int = 0,
        bottomPadding: Int = 0,
    ): List<PageInfo> {
        if (allLines.isEmpty()) return emptyList()

        val pages = mutableListOf<PageInfo>()
        val availableHeight = screenHeightPx - topPadding - bottomPadding
        var lineIndex = 0
        var pageIndex = 0

        while (lineIndex < allLines.size) {
            var currentHeight = 0
            val pageLines = mutableListOf<TextLine>()
            val startGlobalIndex = lineIndex

            while (lineIndex < allLines.size) {
                val line = allLines[lineIndex]
                val lineH = line.lineHeight()
                if (currentHeight + lineH > availableHeight && pageLines.isNotEmpty()) {
                    break
                }
                pageLines.add(line)
                currentHeight += lineH
                lineIndex++
            }

            if (pageLines.isEmpty() && lineIndex < allLines.size) {
                // 单行比屏幕还高，强制塞入
                pageLines.add(allLines[lineIndex])
                lineIndex++
            }

            pages.add(
                PageInfo(
                    lines = pageLines,
                    pageIndex = pageIndex,
                    pageCount = 0, // will fill after
                    startLineGlobalIndex = startGlobalIndex,
                    endLineGlobalIndex = lineIndex - 1,
                )
            )
            pageIndex++
        }

        // Fill pageCount
        val total = pages.size
        return pages.map { it.copy(pageCount = total) }
    }
}
