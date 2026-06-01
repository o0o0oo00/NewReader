package com.zcy.reader.ui.page

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.zcy.reader.config.LongPressAction
import com.zcy.reader.engine.pxToDp
import com.zcy.reader.model.TextLine
import com.zcy.reader.state.LocalReaderConfig
import com.zcy.reader.state.LocalReaderPaint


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
    val selectedLineIndex = remember { mutableStateOf<TextLine?>(null) }

    Box(modifier = modifier.height(totalHeight)) {
        // 选中背景层
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp, 0.dp, 0.dp, 0.dp)
                .offset(0.dp, (-4).dp),
            onDraw = {
                drawBgRect(selectedLineIndex.value, textLines, longPressAction)
            }
        )

        // 文本层 + 手势
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(textLines) {
                    detectTapGestures(
                        onPress = {
                            selectedLineIndex.value = null
                        },
                        onDoubleTap = { onDoubleTap.invoke() },
                        onLongPress = {
                            val hitLine = textLines.find { line ->
                                line.containsY(it.y.toInt())
                            }
                            if (hitLine != null) {
                                selectedLineIndex.value = hitLine
                                onLongPressLine?.invoke(hitLine)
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
    selectedLine: TextLine?,
    textLines: List<TextLine>,
    longPressAction: LongPressAction,
) {
    selectedLine?.let { sel ->
        val bgColor = Color(0xFFd1ebe3)

        when (longPressAction) {
            LongPressAction.PARAGRAPH -> {
                val currentLines = textLines.filter { it.paragraphIndex == sel.paragraphIndex }
                if (currentLines.isEmpty()) return

                val first = currentLines.first()
                if (currentLines.size > 1) {
                    drawRect(
                        color = bgColor,
                        topLeft = Offset(0f, first.top.toFloat()),
                        size = Size(first.end, first.lineHeight().toFloat())
                    )
                }
                if (currentLines.size > 2) {
                    val second = currentLines[1]
                    val lastSecond = currentLines[currentLines.size - 2]
                    drawRect(
                        color = bgColor,
                        topLeft = Offset(0f, second.top.toFloat()),
                        size = Size(second.end, (lastSecond.bottom - second.top).toFloat())
                    )
                }
                val last = currentLines.last()
                drawRect(
                    color = bgColor,
                    topLeft = Offset(0f, last.top.toFloat()),
                    size = Size(last.end, last.lineHeight().toFloat())
                )
            }

            LongPressAction.SENTENCE -> {
                val targetSentence = sel.chars.firstOrNull()?.sentenceIndex ?: return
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
    Canvas(modifier = Modifier.fillMaxSize()) {
        for (line in textLines) {
            line.chars.forEach { char ->
                drawContext.canvas.nativeCanvas.apply {
                    drawText(char.char, char.start, line.baseLine, paint)
                }
            }
        }
    }
}
