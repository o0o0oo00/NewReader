package com.zcy.reader.config

val fontSizeList = listOf<Int>(15, 17, 19, 21, 23, 25, 27, 29, 32, 36, 40)
val titleFontSizeList = listOf<Int>(21, 23, 25, 27, 29, 31, 33, 36, 37, 40, 44)
val lineSpacingList =
    listOf<Float>(9f, 8.6f, 10.2f, 11.8f, 12.4f, 13f, 14.6f, 16.2f, 21.6f, 19.8f, 19f)
val letterSpacingList =
    listOf<Float>(0.01f, 0.01f, 0.1f, 0.01f, 0.01f, 0.01f, 0.01f, 0.01f, 0.01f, 0.01f, 0.03f)
val titleSpacingList =
    listOf<Float>(15.8f, 15.4f, 15f, 14.6f, 14.2f, 13.8f, 13.4f, 15f, 16.6f, 17f, 18.2f)
val paragraphSpacingList = listOf<Int>(14, 18, 18, 18, 18, 18, 18, 18, 18, 36, 36)
val paddingStartEnd = listOf<Int>(12, 13, 14, 15, 16, 17, 18, 20, 22, 24, 26)

//val spacingMultipliers = listOf(0.8f, 1.0f, 1.2f)
//val spacingLevelNames = listOf("紧凑", "标准", "宽松")

data class ReaderTextConfig(
    val fontSizeIndex: Int = 5,
    val spacingLevel: Int = 1,
    val paddingIndex: Int = 1,
) {

    val fontSize: Int get() = fontSizeList[fontSizeIndex.coerceIn(fontSizeList.indices)]
    private val spacingMultiplier: Float = 1f
//        get() = spacingMultipliers[spacingLevel.coerceIn(spacingMultipliers.indices)]

    val lineSpacing: Float
        get() = lineSpacingList[fontSizeIndex.coerceIn(lineSpacingList.indices)] * spacingMultiplier

    val paragraphSpacing: Int
        get() = (paragraphSpacingList[fontSizeIndex.coerceIn(
            paragraphSpacingList.indices
        )] * spacingMultiplier).toInt()

    val padding: Float
        get() =
            paddingStartEnd[paddingIndex.coerceIn(paddingStartEnd.indices)] * spacingMultiplier
}
