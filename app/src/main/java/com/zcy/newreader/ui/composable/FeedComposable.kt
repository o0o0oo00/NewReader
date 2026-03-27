package com.zcy.newreader.ui.composable

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.zcy.newreader.ui.data.UiItem
import com.zcy.newreader.ui.viewmodel.FeedViewModel
import com.zcy.newreader.ui.viewmodel.LoadState


@Composable
fun FeedScreen(modifier: Modifier, viewModel: FeedViewModel = hiltViewModel()) {
    // 收集状态
    val contentState by viewModel.contentState.collectAsState()
    val recState by viewModel.recState.collectAsState()

    // 【核心逻辑】根据当前状态动态构建列表数据
    // 每次状态变化，这个列表都会重新构建，从而触发 LazyColumn 刷新
    val displayItems = buildDisplayList(contentState, recState)

    LazyColumn(
        modifier = modifier.background(Color.Gray),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(
            items = displayItems,
            // 必须提供稳定的 Key，否则切换 Loading->Data 时会有闪烁或动画异常
            key = { item ->
                when (item) {
                    is UiItem.ContentItem -> "content_${item.id}"
                    is UiItem.RecommendationItem -> "rec_${item.id}"
                    is UiItem.RecommendationHeader -> "rec_header"
                    is UiItem.ContentLoadingPlaceholder -> "content_loading"
                    is UiItem.RecommendationLoadingPlaceholder -> "rec_loading"
                    is UiItem.ErrorItem -> "error_${item.message}"
                    else -> ""
                }
            }
        ) { item ->
            when (item) {
                is UiItem.ContentItem -> ContentCard(item)
                is UiItem.RecommendationHeader -> SectionHeader(title = "猜你喜欢")
                is UiItem.RecommendationItem -> RecCard(item)

                // 渲染占位符 (Skeleton)
                UiItem.ContentLoadingPlaceholder -> ContentSkeleton()
                UiItem.RecommendationLoadingPlaceholder -> RecSkeleton()

                is UiItem.ErrorItem -> ErrorText(item.message)
                else -> {}
            }
        }
    }
}

// 构建列表的逻辑函数
private fun buildDisplayList(
    contentState: LoadState<List<UiItem.ContentItem>>,
    recState: LoadState<List<UiItem.RecommendationItem>>
): List<UiItem> {
    val list = mutableListOf<UiItem>()

    // 1. 处理主要内容区域
    when (contentState) {
        is LoadState.Loading -> {
            // 内容加载中：添加一个或多个占位符，保持布局高度稳定
            list.add(UiItem.ContentLoadingPlaceholder)
        }

        is LoadState.Success -> {
            // 内容成功：添加真实数据
            list.addAll(contentState.data)

            // 2. 只有当内容成功后，才考虑展示推荐区域
            // 如果推荐还在加载中
            if (recState is LoadState.Loading || recState is LoadState.Idle) {
                list.add(UiItem.RecommendationHeader)
                list.add(UiItem.RecommendationLoadingPlaceholder)
            } else if (recState is LoadState.Success) {
                // 推荐也成功了
                if (recState.data.isNotEmpty()) {
                    list.add(UiItem.RecommendationHeader)
                    list.addAll(recState.data)
                }
            } else if (recState is LoadState.Error) {
                // 推荐失败，可选：显示错误或忽略
            }
        }

        is LoadState.Error -> {
            list.add(UiItem.ErrorItem(contentState.msg))
        }

        is LoadState.Idle -> {
            // 初始状态，可根据需求决定是否显示加载
            list.add(UiItem.ContentLoadingPlaceholder)
        }
    }

    return list
}

// --- 具体的 Composable 组件 (简化版) ---
@Composable
fun ContentCard(item: UiItem.ContentItem) {
    Card(modifier = Modifier
        .fillMaxWidth()
        .height(1000.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = item.text, fontWeight = FontWeight.Bold)
            Text(text = item.text)
        }
    }
}

@Composable
fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(vertical = 8.dp)
    )
}

@Composable
fun RecCard(item: UiItem.RecommendationItem) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.LightGray)
    ) {
        Text(text = item.recTitle, modifier = Modifier.padding(16.dp))
    }
}

@Composable
fun ContentSkeleton() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(100.dp)
            .background(Color.LightGray)
    ) {}
}

@Composable
fun RecSkeleton() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .background(Color.Gray)
    ) {}
}

@Composable
fun ErrorText(msg: String) {
    Text(text = "加载失败: $msg", color = Color.Red)
}