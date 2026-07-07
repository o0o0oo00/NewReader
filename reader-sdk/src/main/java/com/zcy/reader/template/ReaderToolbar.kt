package com.zcy.reader.template

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.zcy.reader.config.ReaderConfig
import com.zcy.reader.config.ReaderThemeType
import com.zcy.reader.ui.NewReaderTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderTopBar(
    title: String,
    onBack: () -> Unit,
) {
    TopAppBar(
        title = {
            Text(
                text = title,
                maxLines = 1,
                style = MaterialTheme.typography.titleMedium,
            )
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "返回",
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
        ),
    )
}

@Composable
fun ReaderBottomBar(
    onToc: () -> Unit,
    onSettings: () -> Unit,
    onNightMode: () -> Unit,
) {
    Column {
        HorizontalDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .navigationBarsPadding(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onToc) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.List,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 4.dp),
                )
                Text("目录", style = MaterialTheme.typography.labelLarge)
            }
            TextButton(onClick = onSettings) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 4.dp),
                )
                Text("设置", style = MaterialTheme.typography.labelLarge)
            }
            TextButton(onClick = onNightMode) {
                Icon(
                    imageVector = Icons.Default.DarkMode,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 4.dp),
                )
                Text("夜间", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Preview(name = "工具栏 · 浅色", showBackground = true)
@Composable
private fun ReaderTopBarPreviewLight() {
    NewReaderTheme(ReaderConfig()) {
        ReaderTopBar(title = "第一章 测试章节标题", onBack = {})
    }
}

@Preview(name = "工具栏 · 深色", showBackground = true)
@Composable
private fun ReaderTopBarPreviewDark() {
    NewReaderTheme(ReaderConfig(theme = ReaderThemeType.DARK)) {
        ReaderTopBar(title = "第一章 测试章节标题", onBack = {})
    }
}

@Preview(name = "底栏 · 浅色", showBackground = true)
@Composable
private fun ReaderBottomBarPreviewLight() {
    NewReaderTheme(ReaderConfig()) {
        ReaderBottomBar(onToc = {}, onSettings = {}, onNightMode = {})
    }
}

@Preview(name = "底栏 · 深色", showBackground = true)
@Composable
private fun ReaderBottomBarPreviewDark() {
    NewReaderTheme(ReaderConfig(theme = ReaderThemeType.DARK)) {
        ReaderBottomBar(onToc = {}, onSettings = {}, onNightMode = {})
    }
}
