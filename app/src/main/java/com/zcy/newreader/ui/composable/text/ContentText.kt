package com.zcy.newreader.ui.composable.text

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.zcy.newreader.data.TextLine
import com.zcy.newreader.ext.dpToPx
import com.zcy.newreader.ext.notMinus
import com.zcy.newreader.ui.LocalScreenPair
import com.zcy.newreader.ui.composable.text.utils.getVectorBitmap


@Composable
fun ContentTextView(
    textLines: List<TextLine>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val density = LocalDensity.current.density

    val visibleWidth = LocalScreenPair.current.first.notMinus - (paddingStart.dpToPx() * 2)


    // 选中状态
    val selectedLineIndex = remember {
        mutableStateOf<TextLine?>(null)
    }
    // 缓存 Paint 对象，避免重复创建
    val paint = remember {
        Paint().apply {
            color = Color.Black.toArgb()
            textSize = 16 * density
            typeface = Typeface.DEFAULT
            isAntiAlias = true
            isSubpixelText = true
        }
    }
    Box() {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp, 0.dp, 0.dp, 0.dp)
                .offset(0.dp, (-4).dp),
            onDraw = {
                drawBgRect(selectedLineIndex.value, textLines, visibleWidth)
            })
        println("重绘内部Box")
        Box(
            modifier = modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            // 按下时取消选中状态
                            if (selectedLineIndex.value != null) {
                                selectedLineIndex.value = null
                            }
                        },
                        onDoubleTap = { /* 双击事件 */ },
                        onLongPress = {
                            val indexOfFirst = textLines.indexOfFirst { line ->
                                line.containsY(it.y.toInt())
                            }
                            if (indexOfFirst != -1) {
                                val selectTextLine = textLines[indexOfFirst]
                                selectedLineIndex.value = selectTextLine
                                println("长按事件${it.y.toInt()} ${selectedLineIndex.value} ${selectTextLine.text}")
                            }
                        },
                        onTap = { }
                    )
                }
        ) {
            println("重绘文本")
            textLines.forEachIndexed { index, line ->
                Canvas(
                    modifier = Modifier.fillMaxSize(),
                    onDraw = {
                        // 绘制选中背景
                        drawSingleTextLine(line, paint, context)
                    }
                )
            }
        }
    }
}
private fun DrawScope.drawBgRect(
    selectedLineIndex: TextLine?,
    textLines: List<TextLine>,
    visibleWidth: Float
) {
    selectedLineIndex?.apply {
        val currentLines = textLines.filter { it.paragraphIndex == paragraphIndex }
        val first = currentLines.first()

        val color = Color(0xFFd1ebe3)
        if (currentLines.size > 1) {
            val startOffset = 0f//todo use LocalCompose
            drawRect(
                color = color,
                topLeft = Offset(
                    startOffset,
                    first.top.toFloat()
                ),
                size = Size(
                    visibleWidth,
                    (first.lineHeight()).toFloat()
                )
            )
        }

        if (currentLines.size > 2) {
            val second = currentLines.get(1)
            val lastSecond = currentLines.get(currentLines.size - 2)
            val height = lastSecond.bottom - second.top
            drawRect(
                color = color,
                topLeft = Offset(
                    0f,
                    second.top.toFloat()
                ),
                size = Size(
                    visibleWidth,
                    height.toFloat()
                )
            )
        }
        val last = currentLines.last()
        drawRect(
            color = color,
            topLeft = Offset(
                0f,
                last.top.toFloat()
            ),
            size = Size(
                last.end,
                last.lineHeight().toFloat()
            )
        )
    }
    println("绘制选中背景")
}

private fun DrawScope.drawSingleTextLine(
    line: TextLine,
    paint: Paint,
    context: Context
) {
    line.chars.forEach { char ->
        drawContext.canvas.nativeCanvas.apply {
            drawText(char.char, char.start, line.baseLine, paint)
            line.paragraphCommentCount?.also {
                val bitmap = getVectorBitmap(context, it.count, it.meCount)
                bitmap?.also {
                    drawBitmap(it, line.end, line.top.toFloat(), paint)
                }
            }
        }
    }
}