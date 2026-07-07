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
import com.zcy.reader.config.ReaderEvent
import com.zcy.reader.model.Chapter
import com.zcy.reader.model.ParagraphComment
import com.zcy.reader.state.ReaderViewModel
import com.zcy.reader.ui.ReaderScreen
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    private val shortViewModel: ShortViewModel by viewModels()
    private val readerViewModel: ReaderViewModel by viewModels()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val chapterLoader = AppChapterLoader(shortViewModel.repository)
        val chapters = (1..10000).map { index ->
            Chapter(
                id = "${index + 10000}",
                title = "滕王阁序第${index}章",
                index = index,
                paragraphCommentInfo = listOf(
                    ParagraphComment(
                        paragraphIndex = 0,
                        myCount = Random.nextInt(0, 5),
                        totalCount = Random.nextInt(1, 20),
                        authorCommented = Random.nextBoolean(),
                    )
                ),
                commentedSentenceIndices = (1..Random.nextInt(0, 8))
                    .map { Random.nextInt(0, 60) }
                    .toSet(),
            )
        }

        readerViewModel.onEvent = { event ->
            runOnUiThread {
                when (event) {
                    is ReaderEvent.SentenceTap -> {
                        Toast.makeText(this, "句评: ${event.textChar.char}", Toast.LENGTH_SHORT)
                            .show()
                    }

                    is ReaderEvent.BubbleTap -> {
                        Toast.makeText(
                            this,
                            "段落评: ${event.paragraphComment.paragraphIndex}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }

                    is ReaderEvent.SelectionChanged -> {
                        Toast.makeText(
                            this,
                            "选中: ${event.info}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }

                    is ReaderEvent.EmptyAreaTap -> {
                        readerViewModel.toggleSettings()
                    }
                }
            }
        }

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
