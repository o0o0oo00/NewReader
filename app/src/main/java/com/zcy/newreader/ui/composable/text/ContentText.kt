package com.zcy.newreader.ui.composable.text

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import com.zcy.newreader.data.TextLine
import com.zcy.newreader.ui.viewmodel.ShortViewModel


@Composable
fun PrecomputedTextView(
    textLines: List<TextLine>,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current.density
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
    Box(modifier = modifier.fillMaxSize()) {
        Canvas(
            modifier = Modifier.fillMaxSize(),
            onDraw = {
                drawPrecomputedText(textLines, paint)
            }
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