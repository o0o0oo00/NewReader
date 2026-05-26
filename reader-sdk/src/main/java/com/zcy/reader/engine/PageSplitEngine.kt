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

        // 可用内容高度
        val contentHeight = max(0, screenHeightPx - topPadding - bottomPadding)
        // 预计算每行的原始高度（避免重复减法）
        val lineHeights = allLines.map { it.bottom - it.top }

        // 临时存储每页的信息：页内行（原始引用）、起始索引、结束索引
        data class PageAccumulator(
            val lines: MutableList<TextLine> = mutableListOf(),
            var startIndex: Int = -1,
            var endIndex: Int = -1
        )

        val pages = mutableListOf<PageAccumulator>()
        var currentPage = PageAccumulator()
        var currentPageHeight = 0

        for ((idx, line) in allLines.withIndex()) {
            val lineHeight = lineHeights[idx]

            // 当前页没有任何内容：必须开启新页
            if (currentPage.lines.isEmpty()) {
                currentPage.startIndex = idx
                currentPage.lines.add(line)
                currentPageHeight = lineHeight
                continue
            }

            // 尝试将当前行加入当前页
            if (currentPageHeight + lineHeight <= contentHeight) {
                // 放得下
                currentPage.lines.add(line)
                currentPageHeight += lineHeight
            } else {
                // 放不下：结束当前页，开启新页
                currentPage.endIndex = idx - 1
                pages.add(currentPage)

                // 新页
                currentPage = PageAccumulator()
                currentPage.startIndex = idx
                currentPage.lines.add(line)
                currentPageHeight = lineHeight
            }
        }

        // 处理最后一页
        if (currentPage.lines.isNotEmpty()) {
            currentPage.endIndex = allLines.lastIndex
            pages.add(currentPage)
        }

        // 为每页重新计算行内坐标（相对于页面顶部），并构建 PageInfo
        val totalPages = pages.size
        return pages.mapIndexed { pageIdx, acc ->
            val relayoutedLines = relayoutPageLines(acc.lines, lineHeights.slice(acc.startIndex..acc.endIndex))
            PageInfo(
                lines = relayoutedLines,
                pageIndex = pageIdx,
                pageCount = totalPages,
                startLineGlobalIndex = acc.startIndex,
                endLineGlobalIndex = acc.endIndex
            )
        }
    }

    /**
     * 将一页内的原始行重新排版，使第一行 top = 0，后续行依次累加高度。
     * @param lines 原始行对象（顺序不变）
     * @param heights 对应行的高度列表（与 lines 同长度）
     * @return 重新计算 top/bottom 后的新行列表
     */
    private fun relayoutPageLines(
        lines: List<TextLine>,
        heights: List<Int>
    ): List<TextLine> {
        var currentTop = 0
        return lines.zip(heights).map { (line, height) ->
            val newBottom = currentTop + height
            line.copy(
                top = currentTop,
                bottom = newBottom
            ).also {
                currentTop = newBottom
            }
        }
    }
}