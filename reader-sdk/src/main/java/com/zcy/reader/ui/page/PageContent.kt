package com.zcy.reader.ui.page

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zcy.reader.config.LongPressAction
import com.zcy.reader.event.ReaderEvent
import com.zcy.reader.config.SelectionInfo
import com.zcy.reader.engine.dpToPx
import com.zcy.reader.engine.pxToDp
import com.zcy.reader.model.TextLine
import com.zcy.reader.state.LocalReaderConfig
import com.zcy.reader.state.LocalReaderPaint
import com.zcy.reader.state.ReaderViewModel

@Composable
fun PageWithGesture(
    modifier: Modifier = Modifier,
    chapterTitle: String? = null,
    textLines: List<TextLine>,
) {
    if (textLines.isEmpty()) return

    val totalHeightPx = remember(textLines) {
        textLines.last().bottom
    }
    if (totalHeightPx <= 0) return

    val longPressAction = LocalReaderConfig.current.longPressAction
    val readerViewModel = viewModel<ReaderViewModel>()
    val totalHeight = totalHeightPx.pxToDp().dp
    val sw = LocalConfiguration.current.screenWidthDp

    Column(modifier = modifier.width(sw.dp)) {
        chapterTitle?.also {
            Text(
                text = it,
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(start = 12.dp, top = 16.dp, bottom = 8.dp)
            )
        }
        Box(modifier = Modifier.height(totalHeight).fillMaxWidth()) {
            // 选中背景层
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(0.dp, (-4).dp),
                onDraw = {
                    drawBgRect(readerViewModel.selectedInfo, textLines, longPressAction)
                }
            )

            // 文本层 + 手势
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(textLines) {
                        dispatcherPoint(textLines, readerViewModel)
                    }
            ) {
                PageContent(textLines = textLines)
            }
        }

    }

}

private suspend fun PointerInputScope.dispatcherPoint(
    textLines: List<TextLine>,
    readerViewModel: ReaderViewModel,
) {
    detectTapGestures(
        onPress = {
//                            readerViewModel.updateSelectedInfo(null)
        },
        onDoubleTap = { },
        onLongPress = {
            val hitLine = textLines.find { line ->
                line.containsY(it.y.toInt())
            }
            if (hitLine != null) {
                // 根据点击 x 找到具体字符，取该字符的 sentenceIndex
                val hitChar = hitLine.chars.find { char ->
                    char.contains(it.x)
                }
                readerViewModel.updateSelectedInfo(
                    SelectionInfo(
                        paragraphIndex = hitLine.paragraphIndex,
                        sentenceIndex = hitChar?.sentenceIndex ?: -1
                    )
                )
            }
        },
        onTap = { offset ->
            val ev = readerViewModel
            val vy = offset.y.toInt()
            var handled = false
            for (line in textLines) {
                if (!line.containsY(vy)) continue
                // 检测气泡点击（使用预计算的 bubbleRect）
                val br = line.bubbleRect
                if (br != null && offset.x in br.left..br.right && offset.y in br.top..br.bottom) {
                    ev.onEvent?.invoke(
                        ReaderEvent.BubbleTap(line.paragraphComment!!, line)
                    )
                    handled = true
                    break
                }
                // 检测句评文字点击
                for (char in line.chars) {
                    if (char.contains(offset.x) && char.hasSentenceComment) {
                        ev.onEvent?.invoke(
                            ReaderEvent.SentenceTap(char, line)
                        )
                        handled = true
                        break
                    }
                }
                if (handled) break
            }
            if (!handled) {
                ev.onEvent?.invoke(ReaderEvent.EmptyAreaTap)
            }
        }
    )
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
        val canvas = drawContext.canvas.nativeCanvas

        // ===== Benchmark: letterSpacing 整行 drawText =====
        val letterPaint = android.graphics.Paint(paint)
        var totalChars = 0
        val tLetterStart = System.nanoTime()
        for (line in textLines) {
            if (line.chars.isEmpty()) continue
            val first = line.chars.first()
            val last = line.chars.last()
            val lineLen = (last.end - first.start)
            val charCount = line.chars.size
            val avgWidth = lineLen / charCount
            val paintAvgWidth = paint.measureText("中")
            letterPaint.letterSpacing = ((avgWidth - paintAvgWidth) / paint.textSize)
            canvas.drawText(line.text, first.start, line.baseLine, letterPaint)
            totalChars += charCount
        }
        val timeLetterSpacing = (System.nanoTime() - tLetterStart) / 1000.0

        // ===== Benchmark: 逐字符 drawText =====
        val tPerCharStart = System.nanoTime()
        for (line in textLines) {
            for (char in line.chars) {
                canvas.drawText(char.char, char.start, line.baseLine, paint)
            }
        }
        val timePerChar = (System.nanoTime() - tPerCharStart) / 1000.0

        Log.d(
            "PageContent_Benchmark",
            "chars=$totalChars, lines=${textLines.size} | " +
                    "逐字符: ${"%.1f".format(timePerChar)}μs | " +
                    "letterSpacing: ${"%.1f".format(timeLetterSpacing)}μs | " +
                    "逐字符是letterSpacing的 ${"%.1f".format(timePerChar / timeLetterSpacing.coerceAtLeast(0.01))}x"
        )

        // ===== 实际渲染（逐字符，保持精确位置） =====
        for (line in textLines) {
            val waveColor = Color(0xFF38BA8F)
            for (char in line.chars) {
                canvas.drawText(char.char, char.start, line.baseLine, paint)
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

            // 段评气泡（使用预计算的 bubbleRect）
            val br = line.bubbleRect ?: continue
            val text = "${line.paragraphComment!!.totalCount}"
            val bubbleW = br.width()
            val bubbleH = br.height()
            drawRoundRect(
                color = Color(0xFF38BA8F),
                topLeft = Offset(br.left, br.top),
                size = Size(bubbleW, bubbleH),
                cornerRadius = CornerRadius(4f.dpToPx())
            )
            canvas.drawText(
                text,
                br.left + (bubbleW - bubblePaint.measureText(text)) / 2f,
                br.top + bubbleH / 2f + bubblePaint.textSize / 3f,
                bubblePaint
            )
        }
    }
}
