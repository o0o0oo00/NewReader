package com.zcy.newreader.ui.composable.text

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.zcy.newreader.data.TextLine


@Composable
fun PrecomputedTextView(
    textLines: List<TextLine>,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current.density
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
                .padding(12.dp, 0.dp, 0.dp, 0.dp), onDraw = {
                selectedLineIndex.value?.apply {
                    val isLastLine = isParagraphLastLine
                    chars.forEach { char ->
                        drawRect(
                            color = Color(0xFFd1ebe3),
                            topLeft = androidx.compose.ui.geometry.Offset(
                                0f,
                                top.toFloat()
                            ),
                            size = androidx.compose.ui.geometry.Size(
                                if (!isLastLine) visibleWidth else char.end - char.start,
                                lineHeight.toFloat()
                            )
                        )
                    }
                }
                println("绘制选中背景")
            })
        println("重绘内部Box")
        Box(
            modifier = modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = { /* 按下事件 */ },
                        onDoubleTap = { /* 双击事件 */ },
                        onLongPress = {
                            val indexOfFirst = textLines.indexOfFirst { line ->
                                line.containsY(it.y.toInt())
                            }
                            if (indexOfFirst != -1) {
                                val selectTextLine = textLines[indexOfFirst]
                                selectedLineIndex.value = selectTextLine
//                                println("长按事件${it.y.toInt()} ${selectedLineIndex.value} ${selectTextLine.text}")
                            }
                        },
                        onTap = {
                            // 点击取消选中状态
                            if (selectedLineIndex.value != null) {
                                selectedLineIndex.value = null
                            }
                        }
                    )
                }
        ) {
            println("重绘文本")
            textLines.forEachIndexed { index, line ->
                Canvas(
                    modifier = Modifier.fillMaxSize(),
                    onDraw = {
                        // 绘制选中背景
                        drawSingleTextLine(line, paint)
                    }
                )
            }
        }
    }

}

private fun DrawScope.drawSingleTextLine(
    line: TextLine,
    paint: Paint
) {
    line.chars.forEach { char ->
        drawContext.canvas.nativeCanvas.drawText(
            char.char,
            char.start,
            line.baseLine,
            paint
        )
    }
}

private fun DrawScope.drawPrecomputedText(
    textLines: List<TextLine>,
    paint: Paint
) {
    // 绘制循环保持高效
    textLines.forEach { line ->
        line.chars.forEach { char ->
            drawContext.canvas.nativeCanvas.drawText(
                char.char,
                char.start,
                line.baseLine,
                paint
            )
        }
    }
}