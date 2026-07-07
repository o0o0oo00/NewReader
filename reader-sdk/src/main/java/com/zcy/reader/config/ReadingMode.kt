package com.zcy.reader.config

enum class ReadingMode {
    VERTICAL_SCROLL,
    HORIZONTAL_PAGE
}


/** 选中信息 */
data class SelectionInfo(val paragraphIndex: Int = -1, val sentenceIndex: Int = -1)
