package com.zcy.reader.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zcy.reader.config.LongPressAction
import com.zcy.reader.config.ReaderFontFamily
import com.zcy.reader.model.PageInfo
import com.zcy.reader.model.SelectionInfo
import com.zcy.reader.model.TextLine
import com.zcy.reader.state.ReaderState
import kotlin.math.roundToInt

@Composable
internal fun ReaderPageItem(
    state: ReaderState,
    page: PageInfo,
    chapterTitle: String?,
    modifier: Modifier = Modifier,
) {
    val config = state.config
    val textConfig = config.textConfig
    val colorScheme = MaterialTheme.colorScheme
    val textStyle = remember(textConfig.fontSize, textConfig.fontFamily, colorScheme.onBackground) {
        TextStyle(
            fontSize = textConfig.fontSize.sp,
            fontFamily = textConfig.fontFamily.toComposeFontFamily(),
            color = colorScheme.onBackground,
        )
    }
    val measurer = rememberTextMeasurer()
    val layoutCache = remember(page, measurer, textStyle) { HashMap<String, TextLayoutResult>() }

    Box(modifier = modifier.background(colorScheme.background)) {
        if (chapterTitle != null) {
            Text(
                text = chapterTitle,
                style = MaterialTheme.typography.titleLarge,
                color = colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .padding(
                        start = textConfig.padding.dp,
                        end = textConfig.padding.dp,
                        top = (config.topFixedPaddingDp + 4).dp,
                    ),
            )
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            drawReaderPage(
                page = page,
                measurer = measurer,
                textStyle = textStyle,
                commentColor = colorScheme.primary,
                bubbleTextColor = colorScheme.onPrimary,
                selectionColor = colorScheme.primary.copy(alpha = 0.20f),
                selectedInfo = state.selectedInfo,
                longPressAction = config.longPressAction,
                layoutCache = layoutCache,
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(page, config.longPressAction, config.tapToTurnPages) {
                    val viewportWidthPx = size.width.toFloat()
                    detectTapGestures(
                        onLongPress = { position -> handleLongPress(position, page, state) },
                        onTap = { position -> handleTap(position, page, state, viewportWidthPx) },
                    )
                }
        )
    }
}

private fun handleLongPress(position: Offset, page: PageInfo, state: ReaderState) {
    val y = position.y.roundToInt()
    val line = page.lines.firstOrNull { y in it.top..it.bottom } ?: return
    val hitChar = line.chars.firstOrNull { position.x in it.start..it.end }
    state.updateSelectedInfo(
        SelectionInfo(
            paragraphIndex = line.paragraphIndex,
            sentenceIndex = hitChar?.sentenceIndex ?: -1,
        )
    )
}

internal fun ReaderFontFamily.toComposeFontFamily(): FontFamily = when (this) {
    ReaderFontFamily.DEFAULT -> FontFamily.Default
    ReaderFontFamily.SERIF -> FontFamily.Serif
    ReaderFontFamily.SANS_SERIF -> FontFamily.SansSerif
    ReaderFontFamily.MONOSPACE -> FontFamily.Monospace
}

private fun handleTap(position: Offset, page: PageInfo, state: ReaderState, viewportWidthPx: Float) {
    for (line in page.lines) {
        if (position.y < line.top || position.y > line.bottom) continue
        val bubble = line.bubbleRect
        val comment = line.paragraphComment
        if (bubble != null && comment != null &&
            position.x in bubble.left..bubble.right && position.y in bubble.top..bubble.bottom
        ) {
            state.notifyParagraphCommentClick(comment)
            return
        }
        for (ch in line.chars) {
            if (ch.hasSentenceComment && position.x in ch.start..ch.end) {
                state.notifySentenceCommentClick(line, ch)
                return
            }
        }
    }
    val config = state.config
    if (config.tapToTurnPages && !state.showBars && viewportWidthPx > 0f) {
        val fraction = position.x / viewportWidthPx
        if (fraction < 0.32f) {
            state.goToPreviousPage()
            return
        }
        if (fraction > 0.68f) {
            state.goToNextPage()
            return
        }
    }
    state.handleEmptyAreaTap()
}

private fun DrawScope.drawReaderPage(
    page: PageInfo,
    measurer: TextMeasurer,
    textStyle: TextStyle,
    commentColor: Color,
    bubbleTextColor: Color,
    selectionColor: Color,
    selectedInfo: SelectionInfo?,
    longPressAction: LongPressAction,
    layoutCache: MutableMap<String, TextLayoutResult>,
) {
    drawSelection(selectedInfo, longPressAction, page, selectionColor)

    val waveStep = 4.dp.toPx()
    val waveAmp = 1.5.dp.toPx()
    val waveGap = 2.dp.toPx()
    val waveStroke = 1.dp.toPx()
    val bubbleCorner = CornerRadius(4.dp.toPx())
    val bubbleStyle = TextStyle(fontSize = 9.sp, color = bubbleTextColor)

    for (line in page.lines) {
        for (ch in line.chars) {
            val layout = layoutCache.getOrPut(ch.char) {
                measurer.measure(
                    text = AnnotatedString(ch.char),
                    style = textStyle,
                    overflow = TextOverflow.Clip,
                    softWrap = false,
                    maxLines = 1,
                )
            }
            drawText(layout, topLeft = Offset(ch.start, line.baseLine - layout.firstBaseline))
            if (ch.hasSentenceComment) {
                drawWavyUnderline(
                    startX = ch.start,
                    endX = ch.end,
                    baseY = line.baseLine + waveGap,
                    step = waveStep,
                    amplitude = waveAmp,
                    strokeWidth = waveStroke,
                    color = commentColor,
                )
            }
        }

        val bubble = line.bubbleRect
        val comment = line.paragraphComment
        if (bubble != null && comment != null) {
            drawRoundRect(
                color = commentColor,
                topLeft = Offset(bubble.left, bubble.top),
                size = Size(bubble.width(), bubble.height()),
                cornerRadius = bubbleCorner,
            )
            val label = measurer.measure(
                text = AnnotatedString(comment.totalCount.toString()),
                style = bubbleStyle,
                overflow = TextOverflow.Clip,
                softWrap = false,
                maxLines = 1,
            )
            drawText(
                textLayoutResult = label,
                topLeft = Offset(
                    x = bubble.left + (bubble.width() - label.size.width) / 2f,
                    y = bubble.top + (bubble.height() - label.size.height) / 2f,
                ),
            )
        }
    }
}

private fun DrawScope.drawSelection(
    selectedInfo: SelectionInfo?,
    action: LongPressAction,
    page: PageInfo,
    color: Color,
) {
    if (selectedInfo == null) return
    when (action) {
        LongPressAction.PARAGRAPH -> {
            for (line in page.lines) {
                if (line.paragraphIndex != selectedInfo.paragraphIndex) continue
                val startX = line.chars.firstOrNull()?.start ?: 0f
                if (line.end > startX) {
                    drawRect(
                        color = color,
                        topLeft = Offset(startX, line.top.toFloat()),
                        size = Size(line.end - startX, line.lineHeight().toFloat()),
                    )
                }
            }
        }

        LongPressAction.SENTENCE -> {
            if (selectedInfo.sentenceIndex < 0) return
            for (line in page.lines) {
                val chars = line.chars.filter { it.sentenceIndex == selectedInfo.sentenceIndex }
                if (chars.isEmpty()) continue
                val startX = chars.minOf { it.start }
                val endX = chars.maxOf { it.end }
                if (endX > startX) {
                    drawRect(
                        color = color,
                        topLeft = Offset(startX, line.top.toFloat()),
                        size = Size(endX - startX, line.lineHeight().toFloat()),
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawWavyUnderline(
    startX: Float,
    endX: Float,
    baseY: Float,
    step: Float,
    amplitude: Float,
    strokeWidth: Float,
    color: Color,
) {
    if (step <= 0f || endX <= startX) return
    var x = startX
    var up = true
    while (x < endX) {
        val next = minOf(x + step, endX)
        val mid = (x + next) / 2f
        val peakY = if (up) baseY - amplitude else baseY + amplitude
        drawLine(color, Offset(x, baseY), Offset(mid, peakY), strokeWidth, cap = StrokeCap.Round)
        drawLine(color, Offset(mid, peakY), Offset(next, baseY), strokeWidth, cap = StrokeCap.Round)
        up = !up
        x = next
    }
}
