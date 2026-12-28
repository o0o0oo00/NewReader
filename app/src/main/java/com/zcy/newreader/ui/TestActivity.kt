package com.zcy.newreader.ui

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

class TestActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            Text()
        }
    }

    @Preview
    @Composable
    private fun Text() {
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(10) {
                Item(it)
            }
            item {
                LazyColumn(
                    Modifier
                        .height(200.dp)
                        .fillMaxWidth()
                ) {
                    items(10) {
                        Item(it)
                    }
                }
            }
            items(10) {
                Item(it)
            }
        }
    }

    @Composable
    private fun Item(i: Int) {
        Box(Modifier) {
            Text(
                "$i", modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.BLUE)
                    .height(60.dp)
            )
        }

    }
}