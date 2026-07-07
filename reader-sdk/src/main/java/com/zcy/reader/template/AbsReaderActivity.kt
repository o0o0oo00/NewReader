package com.zcy.reader.template

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import com.zcy.reader.config.ReaderConfig
import com.zcy.reader.config.ReaderThemeType
import com.zcy.reader.event.ReaderEvent
import com.zcy.reader.model.Chapter
import com.zcy.reader.model.ChapterContentLoader
import com.zcy.reader.state.ReaderViewModel
import com.zcy.reader.ui.NewReaderTheme
import com.zcy.reader.ui.ReaderScreen

/**
 * 阅读器 Activity 模板基类。
 *
 * **快速开始（同步模式）**：
 * ```
 * class MyReaderActivity : AbsReaderActivity() {
 *     override fun onCreateChapters(): List<Chapter> = chapterDao.getAll()
 *     override fun onCreateChapterLoader(): ChapterContentLoader = MyLoader()
 * }
 * ```
 *
 * **异步模式**（章节元数据也需惰性加载时）：
 * ```
 * class MyReaderActivity : AbsReaderActivity() {
 *     override fun onCreateChapters(): List<Chapter> = emptyList()
 *     override suspend fun onLoadChaptersAsync(): List<Chapter>? = chapterDao.loadAllAsync()
 *     override fun onCreateChapterLoader(): ChapterContentLoader = MyLoader()
 * }
 * ```
 *
 * 模板自带：
 * - [enableEdgeToEdge] 边缘到边缘布局
 * - [Scaffold] + 上工具栏（返回键 + 章节标题）+ 下工具栏（目录 / 设置 / 夜间模式）
 * - [NewReaderTheme] 主题自动同步
 * - 返回键：设置面板关闭 → 双击退出
 */
abstract class AbsReaderActivity : ComponentActivity() {

    // ──────────────────────────────────────────────
    // 必须实现
    // ──────────────────────────────────────────────

    protected abstract fun onCreateChapters(): List<Chapter>
    protected abstract fun onCreateChapterLoader(): ChapterContentLoader

    // ──────────────────────────────────────────────
    // 可选覆写
    // ──────────────────────────────────────────────

    protected open suspend fun onLoadChaptersAsync(): List<Chapter>? = null
    protected open val defaultReaderConfig: ReaderConfig get() = ReaderConfig()
    protected open fun onReaderEvent(event: ReaderEvent) {}
    protected open fun onCreateFloatingActionButton(): @Composable (() -> Unit)? = null

    /**
     * 上工具栏：返回键 + 章节标题。返回 null 则不显示。
     */
    protected open fun onCreateTopBar(): @Composable () -> Unit = {
        DefaultTopBar(
            title = readerViewModel.currentChapterTitle,
            onBack = { onBackPressedDispatcher.onBackPressed() },
        )
    }

    /**
     * 下工具栏：目录 / 设置 / 夜间模式。覆写为 {} 可隐藏。
     */
    protected open fun onCreateBottomBar(): @Composable () -> Unit = {
        DefaultBottomBar(
            onToc = { readerViewModel.toggleSettings() },
            onSettings = { readerViewModel.toggleSettings() },
            onNightMode = { toggleNightMode() },
        )
    }

    protected open fun onCreateLoadingIndicator(): @Composable (() -> Unit) = {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
    }

    // ──────────────────────────────────────────────
    // 内部
    // ──────────────────────────────────────────────

    protected val readerViewModel: ReaderViewModel by lazy {
        ViewModelProvider(this).get(ReaderViewModel::class.java)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val loader = onCreateChapterLoader()
        val fab = onCreateFloatingActionButton()
        val topBar = onCreateTopBar()
        val bottomBar = onCreateBottomBar()

        readerViewModel.onEvent = {
            when (it) {
                ReaderEvent.EmptyAreaTap -> {
                    readerViewModel.toggleBars()
                }
                else -> {}
            }
            onReaderEvent(it)
        }
        readerViewModel.updateConfig(defaultReaderConfig)

        setContent {
            var chapters by remember { mutableStateOf<List<Chapter>?>(null) }
            var isLoading by remember { mutableStateOf(true) }

            LaunchedEffect(Unit) {
                val async = onLoadChaptersAsync()
                chapters = if (async != null) async else onCreateChapters()
                isLoading = false
            }

            if (isLoading) {
                onCreateLoadingIndicator()()
            } else {
                Scaffold { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        ReaderScreen(
                            chapters = chapters ?: emptyList(),
                            chapterLoader = loader,
                            modifier = Modifier.fillMaxSize(),
                        )

                        AnimatedVisibility(
                            visible = readerViewModel.showBars,
                            enter = slideInVertically { -it } + fadeIn(),
                            exit = slideOutVertically { -it } + fadeOut(),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            topBar()
                        }

                        AnimatedVisibility(
                            visible = readerViewModel.showBars,
                            enter = slideInVertically { it } + fadeIn(),
                            exit = slideOutVertically { it } + fadeOut(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter),
                        ) {
                            bottomBar()
                        }

                        if (fab != null) {
                            AnimatedVisibility(
                                visible = readerViewModel.showBars,
                                enter = slideInVertically { it } + fadeIn(),
                                exit = slideOutVertically { it } + fadeOut(),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(16.dp),
                            ) {
                                fab()
                            }
                        }
                    }
                }
            }
        }

        var lastBackPressTime = 0L
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (readerViewModel.settingState()) {
                    readerViewModel.toggleSettings()
                    return
                }
                if (System.currentTimeMillis() - lastBackPressTime < 2000) {
                    finish()
                } else {
                    lastBackPressTime = System.currentTimeMillis()
                    Toast.makeText(
                        this@AbsReaderActivity,
                        "再按一次退出",
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        })
    }

    private fun toggleNightMode() {
        val newTheme = if (readerViewModel.config.theme == ReaderThemeType.DARK) {
            ReaderThemeType.LIGHT
        } else {
            ReaderThemeType.DARK
        }
        readerViewModel.updateConfig(readerViewModel.config.copy(theme = newTheme))
    }
}

// ════════════════════════════════════════════
// 默认上工具栏
// ════════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DefaultTopBar(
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

// ════════════════════════════════════════════
// 默认下工具栏
// ════════════════════════════════════════════

@Composable
private fun DefaultBottomBar(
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
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceEvenly,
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
