package com.zcy.newreader

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.zcy.newreader.ui.composable.FeedScreen
import com.zcy.newreader.ui.theme.NewReaderTheme
import com.zcy.newreader.ui.viewmodel.FeedViewModel

class MainActivity : ComponentActivity() {
    // 2. 使用 by viewModels() 获取 ViewModel
    // 这行代码会自动从 Hilt 获取实例，并处理生命周期
    private val viewModel: FeedViewModel by viewModels()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            NewReaderTheme {
                Scaffold(modifier = Modifier.fillMaxSize(), floatingActionButton = {
                    FloatingActionButton(onClick = {
                        viewModel
                    }) {
                        Icon(Icons.Default.Add, contentDescription = "添加")
                    }
                }) { innerPadding ->
                    FeedScreen(
                        modifier = Modifier
                            .padding(innerPadding)
                            .fillMaxSize()
                    )
                }
            }
        }
    }
}
