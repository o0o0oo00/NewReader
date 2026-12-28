package com.zcy.reader.sample.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.zcy.reader.sample.shared.SampleReaderApp
import com.zcy.reader.state.JsonFileReaderStateStore
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val stateStore = JsonFileReaderStateStore(File(filesDir, "newreader-sample").absolutePath)
        setContent {
            SampleReaderApp(
                stateStore = stateStore,
                onBack = { finish() },
            )
        }
    }
}
