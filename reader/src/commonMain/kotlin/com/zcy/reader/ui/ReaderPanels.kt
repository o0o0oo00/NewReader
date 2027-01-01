package com.zcy.reader.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zcy.reader.config.LongPressAction
import com.zcy.reader.config.ReaderFontFamily
import com.zcy.reader.config.ReaderLineSpacing
import com.zcy.reader.config.ReaderThemeType
import com.zcy.reader.config.ReadingMode
import com.zcy.reader.config.fontSizeList
import com.zcy.reader.state.ReaderState
import kotlin.math.roundToInt

@Composable
internal fun ReaderTopBar(
    title: String,
    onBack: (() -> Unit)?,
    bookmarked: Boolean = false,
    onBookmarkClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.96f))
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "返回",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        } else {
            Spacer(Modifier.width(12.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp),
        )
        if (onBookmarkClick != null) {
            IconButton(onClick = onBookmarkClick) {
                Icon(
                    imageVector = if (bookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = if (bookmarked) "取消书签" else "添加书签",
                    tint = if (bookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
            }
        } else {
            Spacer(Modifier.width(12.dp))
        }
    }
}

@Composable
internal fun ReaderBottomBar(
    onToc: () -> Unit,
    onBookmarks: () -> Unit,
    onSettings: () -> Unit,
    onNightMode: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BarButton(Icons.AutoMirrored.Filled.List, "目录", onToc)
        BarButton(Icons.Outlined.BookmarkBorder, "书签", onBookmarks)
        BarButton(Icons.Default.Settings, "设置", onSettings)
        BarButton(Icons.Default.DarkMode, "夜间", onNightMode)
    }
}

@Composable
private fun BarButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
internal fun BoxScope.ReaderSettingsPanel(state: ReaderState) {
    Box(
        modifier = Modifier
            .matchParentSize()
            .background(Color.Black.copy(alpha = 0.25f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { state.toggleSettings() }
    )

    Column(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .heightIn(max = 580.dp)
            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
            .background(MaterialTheme.colorScheme.surface)
            .pointerInput(Unit) { detectTapGestures { } }
            .verticalScroll(rememberScrollState())
            .padding(top = 8.dp, bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .width(36.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
        )
        Spacer(Modifier.height(14.dp))

        val config = state.config
        if (state.chapters.size > 1) {
            ChapterSliderSection(state)
            PanelDivider()
        }
        ThemeSection(
            current = config.theme,
            onSelected = { state.updateConfig(config.copy(theme = it)) },
        )
        PanelDivider()
        FontFamilySection(
            current = config.textConfig.fontFamily,
            onSelected = {
                state.updateConfig(config.copy(textConfig = config.textConfig.copy(fontFamily = it)))
            },
        )
        PanelDivider()
        FontSizeSection(
            currentIndex = config.textConfig.fontSizeIndex,
            onSelected = { state.updateConfig(config.copy(textConfig = config.textConfig.copy(fontSizeIndex = it))) },
        )
        PanelDivider()
        LineSpacingSection(
            current = config.textConfig.lineSpacingLevel,
            onSelected = {
                state.updateConfig(config.copy(textConfig = config.textConfig.copy(lineSpacingLevel = it)))
            },
        )
        PanelDivider()
        BrightnessSection(
            brightness = config.brightness,
            onBrightnessChange = state::setBrightness,
        )
        PanelDivider()
        ReadingModeSection(
            current = config.readingMode,
            onSelected = { state.updateConfig(config.copy(readingMode = it)) },
        )
        PanelDivider()
        LongPressSection(
            current = config.longPressAction,
            onSelected = { state.updateConfig(config.copy(longPressAction = it)) },
        )
        PanelDivider()
        TapToTurnSection(
            enabled = config.tapToTurnPages,
            onEnabledChange = { state.updateConfig(config.copy(tapToTurnPages = it)) },
        )
    }
}

@Composable
private fun ChapterSliderSection(state: ReaderState) {
    var sliderValue by remember { mutableFloatStateOf(state.currentChapterIndex.toFloat()) }
    LaunchedEffect(state.currentChapterIndex) {
        sliderValue = state.currentChapterIndex.toFloat()
    }
    val lastIndex = state.chapters.lastIndex.coerceAtLeast(0)
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionTitle("章节", Modifier.padding(bottom = 0.dp))
            Text(
                text = "${state.currentChapterIndex + 1} / ${state.chapters.size}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = sliderValue.coerceIn(0f, lastIndex.toFloat()),
            onValueChange = { sliderValue = it },
            onValueChangeFinished = { state.seekToChapter(sliderValue.roundToInt()) },
            valueRange = 0f..lastIndex.toFloat(),
        )
    }
}

@Composable
private fun ThemeSection(current: ReaderThemeType, onSelected: (ReaderThemeType) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        SectionTitle("主题")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            listOf(
                ReaderThemeType.LIGHT to "浅色",
                ReaderThemeType.DARK to "深色",
                ReaderThemeType.GREEN to "护眼",
                ReaderThemeType.YELLOW to "暖阳",
            ).forEach { (theme, name) ->
                val selected = current == theme
                val previewColor = theme.colorScheme().background
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(previewColor)
                            .clickable { onSelected(theme) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "已选择",
                                tint = if (theme == ReaderThemeType.DARK) Color.White else theme.colorScheme().primary,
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

@Composable
private fun FontFamilySection(current: ReaderFontFamily, onSelected: (ReaderFontFamily) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        SectionTitle("字体")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SettingChoice(
                label = "默认",
                selected = current == ReaderFontFamily.DEFAULT,
                onClick = { onSelected(ReaderFontFamily.DEFAULT) },
                modifier = Modifier.weight(1f),
            )
            SettingChoice(
                label = "宋体",
                selected = current == ReaderFontFamily.SERIF,
                onClick = { onSelected(ReaderFontFamily.SERIF) },
                modifier = Modifier.weight(1f),
            )
            SettingChoice(
                label = "黑体",
                selected = current == ReaderFontFamily.SANS_SERIF,
                onClick = { onSelected(ReaderFontFamily.SANS_SERIF) },
                modifier = Modifier.weight(1f),
            )
            SettingChoice(
                label = "等宽",
                selected = current == ReaderFontFamily.MONOSPACE,
                onClick = { onSelected(ReaderFontFamily.MONOSPACE) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun LineSpacingSection(current: ReaderLineSpacing, onSelected: (ReaderLineSpacing) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        SectionTitle("行距")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingChoice(
                label = "紧凑",
                selected = current == ReaderLineSpacing.COMPACT,
                onClick = { onSelected(ReaderLineSpacing.COMPACT) },
                modifier = Modifier.weight(1f),
            )
            SettingChoice(
                label = "标准",
                selected = current == ReaderLineSpacing.NORMAL,
                onClick = { onSelected(ReaderLineSpacing.NORMAL) },
                modifier = Modifier.weight(1f),
            )
            SettingChoice(
                label = "宽松",
                selected = current == ReaderLineSpacing.RELAXED,
                onClick = { onSelected(ReaderLineSpacing.RELAXED) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun TapToTurnSection(enabled: Boolean, onEnabledChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = "点击屏幕左右翻页",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "关闭后点击正文任意位置只切换菜单",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            )
        }
        Switch(checked = enabled, onCheckedChange = onEnabledChange)
    }
}

@Composable
private fun FontSizeSection(currentIndex: Int, onSelected: (Int) -> Unit) {
    val index = currentIndex.coerceIn(fontSizeList.indices)
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        SectionTitle("字体大小")
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            FilledTonalIconButton(
                onClick = { if (index > 0) onSelected(index - 1) },
                enabled = index > 0,
            ) {
                Icon(Icons.Default.Remove, contentDescription = "减小字号", modifier = Modifier.size(20.dp))
            }
            Box(modifier = Modifier.width(72.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = fontSizeList[index].toString(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            FilledTonalIconButton(
                onClick = { if (index < fontSizeList.lastIndex) onSelected(index + 1) },
                enabled = index < fontSizeList.lastIndex,
            ) {
                Icon(Icons.Default.Add, contentDescription = "增大字号", modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun BrightnessSection(brightness: Float, onBrightnessChange: (Float) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        SectionTitle("亮度")
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Icon(
                imageVector = Icons.Default.Remove,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Slider(
                value = brightness.coerceIn(0.05f, 1f),
                onValueChange = onBrightnessChange,
                valueRange = 0.05f..1f,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
            )
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ReadingModeSection(current: ReadingMode, onSelected: (ReadingMode) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        SectionTitle("阅读模式")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingChoice(
                label = "竖滑",
                selected = current == ReadingMode.VERTICAL_SCROLL,
                onClick = { onSelected(ReadingMode.VERTICAL_SCROLL) },
                modifier = Modifier.weight(1f),
            )
            SettingChoice(
                label = "横滑",
                selected = current == ReadingMode.HORIZONTAL_PAGE,
                onClick = { onSelected(ReadingMode.HORIZONTAL_PAGE) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun LongPressSection(current: LongPressAction, onSelected: (LongPressAction) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        SectionTitle("长按选择")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingChoice(
                label = "按段落",
                selected = current == LongPressAction.PARAGRAPH,
                onClick = { onSelected(LongPressAction.PARAGRAPH) },
                modifier = Modifier.weight(1f),
            )
            SettingChoice(
                label = "按句子",
                selected = current == LongPressAction.SENTENCE,
                onClick = { onSelected(LongPressAction.SENTENCE) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SettingChoice(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val background by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceVariant,
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(bottom = 8.dp),
    )
}

@Composable
private fun PanelDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}

@Composable
internal fun BoxScope.ReaderTocSheet(state: ReaderState) {
    Box(
        modifier = Modifier
            .matchParentSize()
            .background(Color.Black.copy(alpha = 0.25f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { state.toggleToc() }
    )

    val listState = rememberLazyListState(initialFirstVisibleItemIndex = state.currentChapterIndex)
    Column(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .fillMaxHeight(0.72f)
            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
            .background(MaterialTheme.colorScheme.surface)
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        Text(
            text = "目录 · 共 ${state.chapters.size} 章",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 12.dp),
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().weight(1f),
        ) {
            itemsIndexed(state.chapters, key = { _, chapter -> chapter.id }) { index, chapter ->
                val isCurrent = index == state.currentChapterIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { state.seekToChapter(index) }
                        .padding(vertical = 13.dp, horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${index + 1}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isCurrent) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(36.dp),
                    )
                    Text(
                        text = chapter.title,
                        style = if (isCurrent) MaterialTheme.typography.bodyLarge
                        else MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                        color = if (isCurrent) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                )
            }
        }
    }
}

@Composable
internal fun BoxScope.ReaderBookmarksSheet(state: ReaderState) {
    Box(
        modifier = Modifier
            .matchParentSize()
            .background(Color.Black.copy(alpha = 0.25f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { state.toggleBookmarksSheet() }
    )

    val bookmarks = state.bookmarks
    Column(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .fillMaxHeight(0.55f)
            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
            .background(MaterialTheme.colorScheme.surface)
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        Text(
            text = "书签 · 共 ${bookmarks.size} 个",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 12.dp),
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (bookmarks.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f).padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "还没有书签\n阅读时点击右上角的书签图标即可添加",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
            ) {
                itemsIndexed(
                    bookmarks,
                    key = { index, bookmark -> "${bookmark.chapterIndex}_${bookmark.paragraphIndex}_$index" },
                ) { _, bookmark ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { state.seekToBookmark(bookmark) }
                            .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = bookmark.chapterTitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = bookmark.excerpt.ifBlank { "第 ${bookmark.paragraphIndex + 1} 段" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = { state.removeBookmark(bookmark) }) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = "删除书签",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )
                }
            }
        }
    }
}
