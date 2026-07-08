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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zcy.reader.config.LongPressAction
import com.zcy.reader.config.PageFlipAnimation
import com.zcy.reader.config.ReaderThemeType
import com.zcy.reader.config.ReadingMode
import com.zcy.reader.config.fontSizeList
import com.zcy.reader.state.ReaderViewModel

private val fontFamilyOptions = listOf(
    "系统默认" to null,
    "衬线" to FontFamily.Serif,
    "无衬线" to FontFamily.SansSerif,
    "等宽" to FontFamily.Monospace,
)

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
            .verticalScroll(rememberScrollState())
            .padding(top = 8.dp, bottom = 16.dp)
    ) {
        Box(
            modifier = Modifier
                .width(32.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f))
                .align(Alignment.CenterHorizontally)
        )

        Spacer(Modifier.height(16.dp))

        if (viewModel.totalChapters > 1) {
            ChapterSliderSection(
                totalChapters = viewModel.totalChapters,
                currentChapter = viewModel.seekToIndex.coerceAtLeast(0),
                onChapterSelected = { viewModel.switchChapter(it) }
            )
            Divider()
        }

        ThemeSection(
            currentTheme = config.theme,
            onThemeSelected = { viewModel.updateConfig(config.copy(theme = it)) }
        )
        Divider()

        FontSizeSection(
            currentFontSizeIndex = config.textConfig.fontSizeIndex,
            onFontSizeChange = { viewModel.updateConfig(config.copy(textConfig = config.textConfig.copy(fontSizeIndex = it))) }
        )
        Divider()

        BrightnessSection(
            brightness = config.brightness,
            onBrightnessChange = { viewModel.setBrightness(it) }
        )
        Divider()

        FontFamilySection(
            currentFontFamily = config.fontFamily,
            onFontFamilyChange = { viewModel.updateConfig(config.copy(fontFamily = it)) }
        )
        Divider()

        ModeSelectionSection(
            currentMode = config.readingMode,
            currentAction = config.longPressAction,
            currentAnimation = config.pageFlipAnimation,
            onModeChange = { viewModel.updateConfig(config.copy(readingMode = it)) },
            onActionChange = { viewModel.updateConfig(config.copy(longPressAction = it)) },
            onAnimationChange = { viewModel.updateConfig(config.copy(pageFlipAnimation = it)) },
        )
        Divider()

        ExtraSettingsSection(
            autoScrollSpeed = config.autoScrollSpeed,
            traditionalChinese = config.traditionalChinese,
            onAutoScrollSpeedChange = { viewModel.updateConfig(config.copy(autoScrollSpeed = it)) },
            onTraditionalChineseChange = { viewModel.updateConfig(config.copy(traditionalChinese = it)) },
        )
    }
}

@Composable
private fun Divider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}

// ════════════════════════════════════════

@Composable
private fun ChapterSliderSection(
    totalChapters: Int,
    currentChapter: Int,
    onChapterSelected: (Int) -> Unit,
) {
    var sliderValue by remember { mutableFloatStateOf(currentChapter.toFloat()) }
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("章节", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "${currentChapter + 1} / ${totalChapters}",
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

@Composable
private fun ThemeSection(
    currentTheme: ReaderThemeType,
    onThemeSelected: (ReaderThemeType) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Text("主题", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(
                Triple(ReaderThemeType.LIGHT, "浅色", Color(0xFFF8F9FA)),
                Triple(ReaderThemeType.DARK, "深色", Color(0xFF1E1E1E)),
                Triple(ReaderThemeType.GREEN, "护眼", Color(0xFFE8F5E9)),
                Triple(ReaderThemeType.YELLOW, "暖阳", Color(0xFFFFF8E1)),
            ).forEach { (theme, name, color) ->
                val isSelected = currentTheme == theme
                val borderColor by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(color).clickable { onThemeSelected(theme) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isSelected) Icon(Icons.Default.Check, contentDescription = null, tint = if (theme == ReaderThemeType.DARK) Color.White else MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(name, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

// ════════════════════════════════════════

@Composable
private fun FontSizeSection(
    currentFontSizeIndex: Int,
    onFontSizeChange: (Int) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Text("字体大小", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            FilledTonalIconButton(
                onClick = { if (currentFontSizeIndex > 0) onFontSizeChange(currentFontSizeIndex - 1) },
                enabled = currentFontSizeIndex > 0,
                colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) { Icon(Icons.Default.Remove, "减小", modifier = Modifier.size(20.dp)) }
            Box(modifier = Modifier.width(72.dp).padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
                Text("${fontSizeList[currentFontSizeIndex]}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            FilledTonalIconButton(
                onClick = { if (currentFontSizeIndex < fontSizeList.lastIndex) onFontSizeChange(currentFontSizeIndex + 1) },
                enabled = currentFontSizeIndex < fontSizeList.lastIndex,
                colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) { Icon(Icons.Default.Add, "增大", modifier = Modifier.size(20.dp)) }
        }
    }
}

// ════════════════════════════════════════

@Composable
private fun BrightnessSection(
    brightness: Float,
    onBrightnessChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Text("亮度", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Slider(
                value = brightness,
                onValueChange = onBrightnessChange,
                valueRange = 0.05f..1f,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
            )
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ════════════════════════════════════════

@Composable
private fun FontFamilySection(
    currentFontFamily: FontFamily?,
    onFontFamilyChange: (FontFamily?) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Text("字体", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            fontFamilyOptions.forEach { (name, font) ->
                val isSelected = currentFontFamily == font
                val bg by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                )
                Box(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(bg).clickable { onFontFamilyChange(font) }.padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        name,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

// ════════════════════════════════════════

@Composable
private fun ModeSelectionSection(
    currentMode: ReadingMode,
    currentAction: LongPressAction,
    currentAnimation: PageFlipAnimation,
    onModeChange: (ReadingMode) -> Unit,
    onActionChange: (LongPressAction) -> Unit,
    onAnimationChange: (PageFlipAnimation) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Text("阅读模式", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(ReadingMode.VERTICAL_SCROLL to "竖滑", ReadingMode.HORIZONTAL_PAGE to "横滑").forEach { (mode, label) ->
                val isSelected = currentMode == mode
                val bg by animateColorAsState(targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                Box(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(bg).clickable { onModeChange(mode) }.padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal, color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("翻页动画", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(PageFlipAnimation.NONE to "无", PageFlipAnimation.SLIDE to "滑动", PageFlipAnimation.COVER to "覆盖").forEach { (anim, label) ->
                val isSelected = currentAnimation == anim
                val bg by animateColorAsState(targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                Box(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(bg).clickable { onAnimationChange(anim) }.padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal, color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("长按操作", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(LongPressAction.PARAGRAPH to "选中段落", LongPressAction.SENTENCE to "选中句子").forEach { (action, label) ->
                val isSelected = currentAction == action
                val bg by animateColorAsState(targetValue = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                Box(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(bg).clickable { onActionChange(action) }.padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal, color = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

// ════════════════════════════════════════

@Composable
private fun ExtraSettingsSection(
    autoScrollSpeed: Int,
    traditionalChinese: Boolean,
    onAutoScrollSpeedChange: (Int) -> Unit,
    onTraditionalChineseChange: (Boolean) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("自动滚屏", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically) {
                listOf(0, 5, 10, 20).forEach { speed ->
                    val isSelected = autoScrollSpeed == speed
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { onAutoScrollSpeedChange(speed) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            if (speed == 0) "关" else "${speed}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("繁体中文", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Switch(checked = traditionalChinese, onCheckedChange = onTraditionalChineseChange)
        }
    }
}
