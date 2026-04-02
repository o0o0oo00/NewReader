package com.zcy.newreader.ui.composable

import android.R.attr.text
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zcy.newreader.data.TextLine
import com.zcy.newreader.ui.UiItem
import com.zcy.newreader.ui.composable.text.PrecomputedTextView
import com.zcy.newreader.ui.composable.text.createTextLines


// --- 具体的 Composable 组件 (简化版) ---
@Composable
fun ContentCard(item: UiItem.ContentItem) {
    println("compose content$item")
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.LightGray)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Content(item.textLines)
        }
    }
}

@Composable
fun Content(textLines: List<TextLine>) {
    PrecomputedTextView(textLines)

}


