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
import androidx.compose.ui.Modifier
import com.zcy.newreader.data.AppChapterLoader
import com.zcy.newreader.ui.viewmodel.ShortViewModel
import com.zcy.reader.model.ChapterMeta
import com.zcy.reader.state.ReaderViewModel
import com.zcy.reader.ui.ReaderScreen

class MainActivity : ComponentActivity() {
    private val shortViewModel: ShortViewModel by viewModels()
    private val readerViewModel: ReaderViewModel by viewModels()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val chapterLoader = AppChapterLoader(shortViewModel.repository)
        val chapters = listOf(
            ChapterMeta(id = "origin", title = "滕王阁序", index = 0),
            ChapterMeta(id = "origin1", title = "滕王阁序1", index = 1),
            ChapterMeta(id = "origin2", title = "滕王阁序2", index = 2),
            ChapterMeta(id = "origin3", title = "滕王阁序3", index = 3),
            ChapterMeta(id = "origin4", title = "滕王阁序4", index = 4)
        )

        setContent {
            Scaffold(
                floatingActionButton = {
                    FloatingActionButton(onClick = {
                        readerViewModel.toggleSettings()
                    }) {
                        Icon(
                            if (readerViewModel.settingState()) Icons.Default.Add else Icons.Default.Settings,
                            contentDescription = if (readerViewModel.settingState()) "关闭设置" else "打开设置"
                        )
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .padding(innerPadding)
                        .fillMaxSize()
                ) {
                    ReaderScreen(
                        chapters = chapters,
                        chapterLoader = chapterLoader,
                        modifier = Modifier.fillMaxSize(),
                    )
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
                    Toast.makeText(this@MainActivity, "再按一次退出", Toast.LENGTH_SHORT).show()
                }
            }
        })
    }

}
