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
import com.zcy.newreader.ui.viewmodel.ShortViewModel
import com.zcy.reader.config.ReaderConfig
import com.zcy.reader.ui.NewReaderTheme
import com.zcy.reader.ui.ReaderSettingsPanel

class MainActivity : ComponentActivity() {
    private val viewModel: ShortViewModel by viewModels()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var showSettings by remember { mutableStateOf(false) }
            // 统一配置，聚合所有设置项
            var readerConfig by remember {
                mutableStateOf(ReaderConfig())
            }

            NewReaderTheme(readerConfig.theme, readerConfig.textConfig) {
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
                            ReaderSettingsPanel(
                                config = readerConfig,
                                onConfigChange = { newConfig ->
                                    readerConfig = newConfig
                                    // 同步到 ViewModel 触发重排
                                    viewModel.textLayoutConfig = newConfig.textConfig
                                    viewModel.reloadContent()
                                },
                                onDismiss = { showSettings = false }
                            )
                        }
                    }
                }
            }
        }

        var lastBackPressTime = 0L
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (System.currentTimeMillis() - lastBackPressTime < 2000) {
                    finish()
                } else {
                    lastBackPressTime = System.currentTimeMillis()
                    Toast.makeText(this@MainActivity, "再按一次退出", Toast.LENGTH_SHORT).show()
                }
            }
        })
    }

}
