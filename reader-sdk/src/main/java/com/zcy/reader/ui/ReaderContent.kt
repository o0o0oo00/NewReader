package com.zcy.reader.ui

import android.text.TextPaint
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.zcy.reader.config.ReaderTextConfig
import com.zcy.reader.engine.createTextLines
import com.zcy.reader.engine.pxToDp
import com.zcy.reader.engine.spToPx
import com.zcy.reader.engine.splitChapter
import com.zcy.reader.model.BookChapter
import com.zcy.reader.model.TextLine

@Composable
fun ReaderContent(
    chapter: BookChapter?,
    textConfig: ReaderTextConfig,
    modifier: Modifier = Modifier,
    onTap: () -> Unit = {},
    onDoubleTap: () -> Unit = {},
    onLongPressLine: ((TextLine) -> Unit)? = null,
) {
    val textLines = remember(chapter, textConfig) {
        chapter?.let {
            createTextLines(
                it.content.splitChapter(),
                textConfig
            )
        } ?: emptyList()
    }
    val totalHeight = remember(textLines) {
        if (textLines.isNotEmpty()) textLines.last().bottom.pxToDp().dp else 0.dp
    }

    val context = LocalContext.current
    val selectedLineIndex = remember { mutableStateOf<TextLine?>(null) }
    val colorScheme = LocalColorScheme.current

    val paint = remember(textConfig) {
        TextPaint().apply {
            color = colorScheme.primary.toArgb()
            textSize = textConfig.fontSize.toFloat().spToPx()
            isAntiAlias = true
            isSubpixelText = true
        }
    }

    Box(modifier = modifier.height(totalHeight)) {
        // 选中背景层
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp, 0.dp, 0.dp, 0.dp)
                .offset(0.dp, (-4).dp),
            onDraw = {
                drawBgRect(selectedLineIndex.value, textLines)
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
                        onDoubleTap = { onDoubleTap() },
                        onLongPress = {
                            val hitLine = textLines.find { line ->
                                line.containsY(it.y.toInt())
                            }
                            if (hitLine != null) {
                                selectedLineIndex.value = hitLine
                                onLongPressLine?.invoke(hitLine)
                            }
                        },
                        onTap = { onTap() }
                    )
                }
        ) {
            textLines.forEach { line ->
                Canvas(
                    modifier = Modifier.fillMaxSize(),
                    onDraw = {
                        drawSingleTextLine(line, paint)
                    }
                )
            }
        }
    }
}

private fun DrawScope.drawBgRect(
    selectedLine: TextLine?,
    textLines: List<TextLine>,
) {
    selectedLine?.let { sel ->
        val currentLines = textLines.filter { it.paragraphIndex == sel.paragraphIndex }
        val first = currentLines.first()
        val bgColor = Color(0xFFd1ebe3)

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
}

fun DrawScope.drawSingleTextLine(
    line: TextLine,
    paint: TextPaint,
) {
    line.chars.forEach { char ->
        drawContext.canvas.nativeCanvas.apply {
            drawText(char.char, char.start, line.baseLine, paint)
        }
    }
}
