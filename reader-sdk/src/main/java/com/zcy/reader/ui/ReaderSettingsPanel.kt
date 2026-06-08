package com.zcy.reader.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.ui.text.font.FontWeight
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
    val surfaceShape = RoundedCornerShape(20.dp)

    Column(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .clip(surfaceShape)
            .background(MaterialTheme.colorScheme.surface)
            .padding(top = 8.dp, bottom = 16.dp)
    ) {
        // 拖拽指示条
        Box(
            modifier = Modifier
                .width(32.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f))
                .align(Alignment.CenterHorizontally)
        )

        Spacer(Modifier.height(16.dp))

        // ── 章节跳转 ──
        if (viewModel.totalChapters > 1) {
            ChapterSliderSection(
                totalChapters = viewModel.totalChapters,
                currentChapter = viewModel.currentChapterIndex,
                onChapterSelected = { viewModel.switchChapter(it) }
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )
        }

        // ── 主题选择 ──
        ThemeSection(
            currentTheme = config.theme,
            onThemeSelected = { theme ->
                viewModel.updateConfig(config.copy(theme = theme))
            }
        )

        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            color = MaterialTheme.colorScheme.outlineVariant
        )

        // ── 字体大小 ──
        FontSizeSection(
            currentFontSizeIndex = config.textConfig.fontSizeIndex,
            onFontSizeChange = { index ->
                viewModel.updateConfig(
                    config.copy(textConfig = config.textConfig.copy(fontSizeIndex = index))
                )
            }
        )

        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            color = MaterialTheme.colorScheme.outlineVariant
        )

        // ── 阅读模式 + 长按操作 ──
        ModeSelectionSection(
            currentMode = config.readingMode,
            currentAction = config.longPressAction,
            onModeChange = { mode ->
                viewModel.updateConfig(config.copy(readingMode = mode))
            },
            onActionChange = { action ->
                viewModel.updateConfig(config.copy(longPressAction = action))
            }
        )
    }
}

// ════════════════════════════════════════
// 章节跳转
// ════════════════════════════════════════

@Composable
private fun ChapterSliderSection(
    totalChapters: Int,
    currentChapter: Int,
    onChapterSelected: (Int) -> Unit,
) {
    var sliderValue by remember { mutableFloatStateOf(currentChapter.toFloat()) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "章节",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "${currentChapter + 1} / ${totalChapters}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = sliderValue,
            onValueChange = { sliderValue = it },
            onValueChangeFinished = { onChapterSelected(sliderValue.toInt()) },
            valueRange = 0f..(totalChapters - 1).coerceAtLeast(0).toFloat(),
            steps = (totalChapters - 2).coerceAtLeast(0),
        )
    }
}

// ════════════════════════════════════════
// 主题选择
// ════════════════════════════════════════

@Composable
private fun ThemeSection(
    currentTheme: ReaderThemeType,
    onThemeSelected: (ReaderThemeType) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Text(
            text = "主题",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val themes = listOf(
                Triple(ReaderThemeType.LIGHT, "浅色", Color(0xFFF8F9FA)),
                Triple(ReaderThemeType.DARK, "深色", Color(0xFF1E1E1E)),
                Triple(ReaderThemeType.GREEN, "护眼", Color(0xFFE8F5E9)),
                Triple(ReaderThemeType.YELLOW, "暖阳", Color(0xFFFFF8E1))
            )
            themes.forEach { (theme, name, color) ->
                val isSelected = currentTheme == theme
                val borderColor by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.primary
                    else Color.Transparent,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(color)
                            .clickable { onThemeSelected(theme) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                                tint = if (theme == ReaderThemeType.DARK) Color.White else MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = name,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

// ════════════════════════════════════════
// 字体大小
// ════════════════════════════════════════

@Composable
private fun FontSizeSection(
    currentFontSizeIndex: Int,
    onFontSizeChange: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Text(
            text = "字体大小",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            val canDecrease = currentFontSizeIndex > 0
            val canIncrease = currentFontSizeIndex < fontSizeList.lastIndex

            FilledTonalIconButton(
                onClick = { if (canDecrease) onFontSizeChange(currentFontSizeIndex - 1) },
                enabled = canDecrease,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            ) {
                Icon(
                    Icons.Default.Remove,
                    contentDescription = "减小",
                    modifier = Modifier.size(20.dp),
                )
            }

            Box(
                modifier = Modifier
                    .width(72.dp)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${fontSizeList[currentFontSizeIndex]}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            FilledTonalIconButton(
                onClick = { if (canIncrease) onFontSizeChange(currentFontSizeIndex + 1) },
                enabled = canIncrease,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            ) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = "增大",
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

// ════════════════════════════════════════
// 模式选择（阅读模式 + 长按操作）
// ════════════════════════════════════════

@Composable
private fun ModeSelectionSection(
    currentMode: ReadingMode,
    currentAction: LongPressAction,
    onModeChange: (ReadingMode) -> Unit,
    onActionChange: (LongPressAction) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        // 阅读模式
        Text(
            text = "阅读模式",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                ReadingMode.VERTICAL_SCROLL to "竖滑",
                ReadingMode.HORIZONTAL_PAGE to "横滑",
            ).forEach { (mode, label) ->
                val isSelected = currentMode == mode
                val bg by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant,
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(bg)
                        .clickable { onModeChange(mode) }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // 长按操作
        Text(
            text = "长按操作",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                LongPressAction.PARAGRAPH to "选中段落",
                LongPressAction.SENTENCE to "选中句子",
            ).forEach { (action, label) ->
                val isSelected = currentAction == action
                val bg by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant,
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(bg)
                        .clickable { onActionChange(action) }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
