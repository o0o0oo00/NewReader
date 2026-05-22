package com.zcy.reader.state

/**
 * 阅读器内部状态
 */
data class ReaderState(
    // 竖滑模式
    val scrollOffset: Float = 0f,
    val maxScrollOffset: Float = 0f,

    // 横滑模式
    val currentPageIndex: Int = 0,
    val totalPages: Int = 0,

    // 通用
    val currentChapterIndex: Int = 0,
    val isLoading: Boolean = false,
) {
    val progress: Float
        get() = when {
            totalPages > 0 -> (currentPageIndex + 1).toFloat() / totalPages
            maxScrollOffset > 0f -> (scrollOffset / maxScrollOffset).coerceIn(0f, 1f)
            else -> 0f
        }
}
