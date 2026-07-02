package com.zcy.reader.engine

/**
 * 平台无关的文本测量结果
 */
data class TextMeasureResult(
    /** 文本总行数 */
    val lineCount: Int,
    /** 每行的起始字符索引 */
    val lineStarts: IntArray,
    /** 每行的结束字符索引 */
    val lineEnds: IntArray,
    /** 每行顶部位置（相对于文本起点） */
    val lineTops: IntArray,
    /** 每行底部位置（相对于文本起点） */
    val lineBottoms: IntArray,
    /** 每行左侧位置 */
    val lineLefts: FloatArray,
    /** 每行右侧位置 */
    val lineRights: FloatArray,
    /** 文本总高度 */
    val height: Int,
) {
    /** 获取指定行的文本内容 */
    fun getLineText(text: String, lineIndex: Int): String {
        if (lineIndex < 0 || lineIndex >= lineCount) return ""
        return text.substring(lineStarts[lineIndex], lineEnds[lineIndex])
    }

    /** 获取指定行的宽度 */
    fun getLineWidth(lineIndex: Int): Float {
        if (lineIndex < 0 || lineIndex >= lineCount) return 0f
        return lineRights[lineIndex] - lineLefts[lineIndex]
    }
}

/**
 * 平台无关的文本测量器接口
 * 同时负责换行排版和字符宽度计算
 */
interface TextMeasurer {
    /**
     * 测量文本在指定宽度内的排版结果
     * @param text 要测量的文本
     * @param textSize 文本大小 (px)
     * @param maxWidth 最大宽度 (px)
     * @param letterSpacing 字间距
     * @return 测量结果
     */
    fun measure(
        text: String,
        textSize: Float,
        maxWidth: Int,
        letterSpacing: Float = 0f,
    ): TextMeasureResult

    /**
     * 测量单个字符的宽度
     * @param c 要测量的字符
     * @return 字符宽度 (px)
     */
    fun measureChar(c: Char): Float
}
