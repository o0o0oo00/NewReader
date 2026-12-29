package com.zcy.reader.sample.desktop

import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.zcy.reader.sample.shared.SampleReaderApp
import com.zcy.reader.state.JsonFileReaderStateStore
import java.io.File

fun main() = application {
    val dataDir = remember { File(System.getProperty("user.home"), ".newreader-sample").absolutePath }
    val stateStore = remember { JsonFileReaderStateStore(dataDir) }
    val windowState = rememberWindowState(width = 760.dp, height = 620.dp)
    Window(
        onCloseRequest = ::exitApplication,
        title = "NewReader Sample",
        state = windowState,
    ) {
        SampleReaderApp(stateStore = stateStore, dataDir = dataDir)
    }
}
