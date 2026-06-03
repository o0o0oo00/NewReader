package com.zcy.reader.ui.page

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.zcy.reader.config.LongPressAction
import com.zcy.reader.engine.dpToPx
import com.zcy.reader.engine.pxToDp
import com.zcy.reader.model.TextLine
import com.zcy.reader.state.LocalReaderConfig
import com.zcy.reader.state.LocalReaderPaint

data class SelectionInfo(val paragraphIndex: Int = -1, val sentenceIndex: Int = -1)


@Composable
fun PageWithGesture(
    modifier: Modifier = Modifier,
    textLines: List<TextLine>,
    onTap: () -> Unit = {},
    onDoubleTap: () -> Unit = {},
    onLongPressLine: ((TextLine) -> Unit)? = null,
) {
    val totalHeight = remember(textLines) {
        if (textLines.isNotEmpty()) textLines.last().bottom.pxToDp().dp else 0.dp
    }
    val longPressAction = LocalReaderConfig.current.longPressAction
    val selectedInfo = remember { mutableStateOf<SelectionInfo?>(null) }

    Box(modifier = modifier.height(totalHeight)) {
        // 选中背景层
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .offset(0.dp, (-4).dp),
            onDraw = {
                drawBgRect(selectedInfo.value, textLines, longPressAction)
            }
        )

        // 文本层 + 手势
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(textLines) {
                    detectTapGestures(
                        onPress = {
                            selectedInfo.value = null
                        },
                        onDoubleTap = { onDoubleTap.invoke() },
                        onLongPress = {
                            val hitLine = textLines.find { line ->
                                line.containsY(it.y.toInt())
                            }
                            if (hitLine != null) {
                                // 根据点击 x 找到具体字符，取该字符的 sentenceIndex
                                val hitChar = hitLine.chars.find { char ->
                                    char.contains(it.x)
                                }
                                selectedInfo.value = SelectionInfo(
                                    paragraphIndex = hitLine.paragraphIndex,
                                    sentenceIndex = hitChar?.sentenceIndex ?: -1
                                )
                            }
                        },
                        onTap = {
                            onTap.invoke()
                        }
                    )
                }
        ) {
            PageContent(textLines = textLines)
        }
    }
}

private fun DrawScope.drawBgRect(
    selectedInfo: SelectionInfo?,
    textLines: List<TextLine>,
    longPressAction: LongPressAction,
) {
    selectedInfo?.let { sel ->
        val bgColor = Color(0xFFd1ebe3)

        when (longPressAction) {
            LongPressAction.PARAGRAPH -> {
                val currentLines = textLines.filter { it.paragraphIndex == sel.paragraphIndex }
                if (currentLines.isEmpty()) return

                currentLines.forEachIndexed { i, line ->
                    // 首行从第一个字的 start 开始（处理缩进），其余行从 0 开始
                    val startX = line.chars.firstOrNull()?.start ?: 0f
                    drawRect(
                        color = bgColor,
                        topLeft = Offset(startX, line.top.toFloat()),
                        size = Size(line.end - startX, line.lineHeight().toFloat())
                    )
                }
            }

            LongPressAction.SENTENCE -> {
                val targetSentence = sel.sentenceIndex
                if (targetSentence < 0) return
                for (line in textLines) {
                    // 找到该行中属于目标句子的字符
                    val sentenceChars = line.chars.filter { it.sentenceIndex == targetSentence }
                    if (sentenceChars.isEmpty()) continue

                    val startX = sentenceChars.first().start
                    val endX = sentenceChars.last().end
                    drawRect(
                        color = bgColor,
                        topLeft = Offset(startX, line.top.toFloat()),
                        size = Size(endX - startX, line.lineHeight().toFloat())
                    )
                }
            }
        }
    }
}


@Composable
private fun PageContent(
    textLines: List<TextLine>,
) {
    val paint = LocalReaderPaint.current
    val bubblePaint = android.graphics.Paint().apply {
        color = android.graphics.Color.WHITE
        textSize = 16f.dpToPx()
        isAntiAlias = true
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        for (line in textLines) {
            val waveColor = Color(0xFF38BA8F)
            for (char in line.chars) {
                drawContext.canvas.nativeCanvas.apply {
                    drawText(char.char, char.start, line.baseLine, paint)
                }
                // 句评波浪线
                if (char.hasSentenceComment) {
                    val waveY = line.baseLine + 2.dpToPx()
                    val amp = 1.5f.dpToPx()
                    val step = 4f.dpToPx()
                    var wx = char.start
                    var up = true
                    while (wx < char.end) {
                        val nextWx = minOf(wx + step, char.end)
                        val my = if (up) waveY - amp else waveY + amp
                        drawLine(
                            color = waveColor,
                            start = Offset(wx, waveY),
                            end = Offset((wx + nextWx) / 2f, my),
                            strokeWidth = 1f.dpToPx()
                        )
                        drawLine(
                            color = waveColor,
                            start = Offset((wx + nextWx) / 2f, my),
                            end = Offset(nextWx, waveY),
                            strokeWidth = 1f.dpToPx()
                        )
                        up = !up
                        wx = nextWx
                    }
                }
            }

            // 段评气泡
            val comment = line.paragraphComment ?: continue
            val text = "${comment.totalCount}"
            val bubbleH = paint.textSize * 0.9f
            val bubbleW = bubbleH * 4f / 3f
            val bubbleX = line.end
            val bubbleY = line.top.toFloat()

            // 气泡背景
            drawRoundRect(
                color = Color(0xFF38BA8F),
                topLeft = Offset(bubbleX, bubbleY),
                size = Size(bubbleW, bubbleH),
                cornerRadius = CornerRadius(4f.dpToPx())
            )
            // 气泡文字居中
            drawContext.canvas.nativeCanvas.drawText(
                text,
                bubbleX + (bubbleW - bubblePaint.measureText(text)) / 2f,
                bubbleY + bubbleH / 2f + bubblePaint.textSize / 3f,
                bubblePaint
            )
        }
    }
}
