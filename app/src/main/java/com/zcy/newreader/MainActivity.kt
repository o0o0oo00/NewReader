package com.zcy.newreader

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.zcy.newreader.ui.composable.FeedScreen
import com.zcy.newreader.ui.composable.main.ThemeSettingsPanel
import com.zcy.newreader.ui.theme.NewReaderTheme
import com.zcy.newreader.ui.theme.ReaderThemeType
import com.zcy.newreader.ui.viewmodel.ShortViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: ShortViewModel by viewModels()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var currentTheme by remember { mutableStateOf(ReaderThemeType.LIGHT) }
            var showSettings by remember { mutableStateOf(false) }
            viewModel.textLayoutConfig
            NewReaderTheme(currentTheme) {
                Scaffold(modifier = Modifier.fillMaxSize(), floatingActionButton = {
                    FloatingActionButton(onClick = {
                        showSettings = !showSettings
                    }) {
                        Icon(
                            if (showSettings) Icons.Default.Add else Icons.Default.Settings,
                            contentDescription = if (showSettings) "关闭设置" else "打开设置"
                        )
                    }
                }) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize()) {
                        FeedScreen(
                            modifier = Modifier
                                .padding(innerPadding)
                                .fillMaxSize()
                        )

                        if (showSettings) {
                            ThemeSettingsPanel(
                                currentTheme = currentTheme,
                                onThemeSelected = { theme ->
                                    currentTheme = theme
                                    showSettings = false
                                },
                                onDismiss = { showSettings = false }
                            )
                        }
                    }
                }
            }
        }

        // 注册回调
        // this 是 LifecycleOwner，确保在 Activity 销毁时自动移除回调，防止内存泄漏
        var lastBackPressTime = 0L
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // 自定义逻辑：双击退出
                if (System.currentTimeMillis() - lastBackPressTime < 2000) {
                    finish() // 退出应用
                } else {
                    lastBackPressTime = System.currentTimeMillis()
                    Toast.makeText(this@MainActivity, "再按一次退出", Toast.LENGTH_SHORT).show()
                    // 注意：这里没有调用 finish()，也没有调用 isEnabled = false，
                    // 所以这次点击会被“消费”掉，不会执行默认返回行为<websource>source_group_web_7</websource>。
                }
            }
        })
    }

}
