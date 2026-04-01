package com.zcy.newreader.ui.composable

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zcy.newreader.ui.UiItem


// --- 具体的 Composable 组件 (简化版) ---
@Composable
fun ContentCard(item: UiItem.ContentItem) {
    println("compose content$item")
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.LightGray)
            .height(300.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            val text = item.bookBean.content
            Text(text = text, fontWeight = FontWeight.Bold)
            Content(text)
        }
    }
}

@Composable
fun Content(text: String) {
    Text(text = text, modifier = Modifier.background(Color.Red))
}


