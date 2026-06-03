package com.zcy.reader.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zcy.reader.config.LongPressAction
import com.zcy.reader.config.ReaderThemeType
import com.zcy.reader.config.ReadingMode
import com.zcy.reader.config.fontSizeList
import com.zcy.reader.state.ReaderViewModel

@Composable
fun BoxScope.ReaderSettingsPanel() {
    val viewModel: ReaderViewModel = viewModel()
    val config = viewModel.config
    Column(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .wrapContentHeight()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // ── 章节跳转 ──
        ChapterSliderSection(
            totalChapters = viewModel.totalChapters,
            currentChapter = viewModel.currentChapterIndex,
            onChapterSelected = { viewModel.switchChapter(it) }
        )

        // ── 主题选择 ──
        ThemeSection(
            currentTheme = config.theme,
            onThemeSelected = { theme ->
                viewModel.updateConfig(config.copy(theme = theme))
            }
        )

        // ── 字体大小 ──
        FontSizeSection(
            currentFontSizeIndex = config.textConfig.fontSizeIndex,
            onFontSizeChange = { index ->
                viewModel.updateConfig(
                    config.copy(
                        textConfig = config.textConfig.copy(
                            fontSizeIndex = index
                        )
                    )
                )
            }
        )

//            // ── 间距控制 ──
//            SpacingSection(
//                currentSpacingLevel = config.textConfig.spacingLevel,
//                onSpacingLevelChange = { level ->
//                    onConfigChange(config.copy(textConfig = config.textConfig.copy(spacingLevel = level)))
//                }
//            )

        // ── 阅读模式 ──
        ReadingModeSection(
            currentMode = config.readingMode,
            onModeChange = { mode ->
                viewModel.updateConfig(config.copy(readingMode = mode))
            }
        )

        // ── 长按操作 ──
        LongPressSection(
            currentAction = config.longPressAction,
            onActionChange = { action ->
                viewModel.updateConfig(config.copy(longPressAction = action))
            }
        )
    }
}

@Composable
private fun ThemeSection(
    currentTheme: ReaderThemeType,
    onThemeSelected: (ReaderThemeType) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = "选择主题", style = MaterialTheme.typography.titleLarge)

        Row(
            modifier = Modifier
                .padding(top = 16.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            val themes = listOf(
                Triple(ReaderThemeType.LIGHT, "浅色", Color.White),
                Triple(ReaderThemeType.DARK, "深色", Color.Black),
                Triple(ReaderThemeType.GREEN, "护眼绿", Color(0xFFE8F5E9)),
                Triple(ReaderThemeType.YELLOW, "护眼黄", Color(0xFFFFF8E1))
            )
            themes.forEach { (theme, name, color) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(color)
                            .size(60.dp)
                            .clickable { onThemeSelected(theme) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (currentTheme == theme) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(30.dp),
                                tint = if (currentTheme == ReaderThemeType.DARK) Color.White else Color.Black
                            )
                        }
                    }
                    Text(text = name, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

@Composable
private fun FontSizeSection(
    currentFontSizeIndex: Int,
    onFontSizeChange: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .padding(top = 24.dp)
            .fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = "字体大小", style = MaterialTheme.typography.titleMedium)

        Row(
            modifier = Modifier.padding(top = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    if (currentFontSizeIndex > 0) onFontSizeChange(currentFontSizeIndex - 1)
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (currentFontSizeIndex > 0) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                    )
            ) {
                Icon(
                    Icons.Default.Remove,
                    contentDescription = "减小字体",
                    tint = if (currentFontSizeIndex > 0) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                )
            }

            Box(
                modifier = Modifier
                    .width(80.dp)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${fontSizeList[currentFontSizeIndex]}",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            IconButton(
                onClick = {
                    if (currentFontSizeIndex < fontSizeList.lastIndex) {
                        onFontSizeChange(currentFontSizeIndex + 1)
                    }
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (currentFontSizeIndex < fontSizeList.lastIndex) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                    )
            ) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = "增大字体",
                    tint = if (currentFontSizeIndex < fontSizeList.lastIndex) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                )
            }
        }
    }
}

@Composable
private fun SpacingSection(
    currentSpacingLevel: Int,
    onSpacingLevelChange: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .padding(top = 24.dp)
            .fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = "间距", style = MaterialTheme.typography.titleMedium)

        Row(
            modifier = Modifier
                .padding(top = 12.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.Center
        ) {

        }
    }
}

@Composable
private fun ReadingModeSection(
    currentMode: ReadingMode,
    onModeChange: (ReadingMode) -> Unit
) {
    Column(
        modifier = Modifier
            .padding(top = 24.dp)
            .fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = "阅读模式", style = MaterialTheme.typography.titleMedium)

        Row(
            modifier = Modifier
                .padding(top = 12.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.Center
        ) {
            listOf(
                ReadingMode.VERTICAL_SCROLL to "竖滑",
                ReadingMode.HORIZONTAL_PAGE to "横滑"
            ).forEach { (mode, label) ->
                val isSelected = currentMode == mode
                Box(
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surface
                        )
                        .clickable { onModeChange(mode) }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun ChapterSliderSection(
    totalChapters: Int,
    currentChapter: Int,
    onChapterSelected: (Int) -> Unit,
) {
    if (totalChapters <= 1) return

    var sliderValue by remember { mutableFloatStateOf(currentChapter.toFloat()) }

    Column(
        modifier = Modifier
            .padding(bottom = 16.dp)
            .fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "第 ${currentChapter + 1} / ${totalChapters} 章",
            style = MaterialTheme.typography.titleMedium,
        )
        Slider(
            value = sliderValue,
            onValueChange = { sliderValue = it },
            onValueChangeFinished = {
                onChapterSelected(sliderValue.toInt())
            },
            valueRange = 0f..(totalChapters - 1).coerceAtLeast(0).toFloat(),
            steps = (totalChapters - 2).coerceAtLeast(0),
        )
    }
}

@Composable
private fun LongPressSection(
    currentAction: LongPressAction,
    onActionChange: (LongPressAction) -> Unit
) {
    Column(
        modifier = Modifier
            .padding(top = 24.dp)
            .fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = "长按操作", style = MaterialTheme.typography.titleMedium)

        Row(
            modifier = Modifier
                .padding(top = 12.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.Center
        ) {
            listOf(
                LongPressAction.PARAGRAPH to "段落",
                LongPressAction.SENTENCE to "句子"
            ).forEach { (action, label) ->
                val isSelected = currentAction == action
                Box(
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surface
                        )
                        .clickable { onActionChange(action) }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }
    }
}
