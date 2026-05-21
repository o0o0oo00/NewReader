package com.zcy.newreader.ui.composable

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import com.zcy.newreader.ext.pxToDp
import com.zcy.newreader.ui.UiItem
import com.zcy.newreader.ui.composable.text.ContentTextView
import com.zcy.newreader.ui.composable.text.paddingStart
import com.zcy.newreader.ui.viewmodel.ShortLoadState
import com.zcy.newreader.ui.viewmodel.ShortViewModel


@Composable
fun FeedScreen(modifier: Modifier, viewModel: ShortViewModel = viewModel()) {
    // 监听字体大小变化，实时更新内容
    LaunchedEffect(viewModel.textLayoutConfig) {
        viewModel.reloadContent()
    }

    // 收集状态
    val contentState by viewModel.contentState.collectAsState()
    val campaignsState by viewModel.campaignsState.collectAsState()
    val recPagingItems = viewModel.recommendationFlow.collectAsLazyPagingItems()

    val lazyListState = rememberLazyListState()
    lazyListState.apply {
        val firstVisibleItemIndex1 = lazyListState.firstVisibleItemIndex
        println("firstVisibleItemIndex$firstVisibleItemIndex1")
    }
    LazyColumn(
        modifier = modifier
            .fillMaxSize(),
        state = lazyListState,
        contentPadding = PaddingValues(0.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // --- 处理主要内容 ---
        when (contentState) {
            is ShortLoadState.Loading -> {
                item {
                    FeedLoading()
                }
            }

            is ShortLoadState.Success -> {
                val contents = (contentState as ShortLoadState.Success).data
                item {
                    Column() {
                        val textLines = contents.textLines
                        val miniHeight = textLines.last().bottom.pxToDp()
                        ContentTextView(
                            textLines,
                            viewModel.textLayoutConfig,
                            Modifier
                                .height(miniHeight.dp)
                                .padding(paddingStart.dp, 0.dp)
                        )
                        // --- 运营活动 ---
                        when (campaignsState) {
                            is ShortLoadState.Loading -> Text("活动加载中")
                            is ShortLoadState.Success -> {
                                val campaigns = (campaignsState as ShortLoadState.Success).data
                                Text("活动 + $campaigns")
                            }

                            is ShortLoadState.Error -> Text("活动加载失败")
                            is ShortLoadState.Idle -> {}
                        }
                    }
                }

                // --- 处理推荐模块 ---
                // 只有当推荐列表有数据或正在加载时才显示 Header
                item { SectionHeader(title = "猜你喜欢") }

                // 使用 items 扩展函数直接渲染 PagingData
                items(
                    count = recPagingItems.itemCount,
                    key = recPagingItems.itemKey { it.bookBean.id }, // 必须提供 Key
                    contentType = recPagingItems.itemContentType { "recommendation" }
                ) { index ->
                    val item = recPagingItems[index]
                    if (item != null) {
                        RecommentBookCard(item)
                    } else {
                        // 这里处理 null 情况（通常发生在占位符开启时，我们关了所以很少见）
                        Box(modifier = Modifier.height(60.dp))
                    }
                }
            }

            is ShortLoadState.Error -> item { Text("主内容加载失败") }
            is ShortLoadState.Idle -> {}
        }


        // --- 底部 Footer (Paging 3 专属 LoadState) ---
        // 监听 Paging 的加载状态
        recPagingItems.apply {
            when {
                // 正在加载下一页
                loadState.append is LoadState.Loading -> {
                    item { LoadingFooter() }
                }
                // 加载出错
                loadState.append is LoadState.Error -> {
                    item {
                        ErrorFooter(onRetry = { retry() })
                    }
                }
                // 数据为空（第一页就空）
                loadState.refresh is LoadState.Error -> {
                    // 处理第一页加载失败
                }
            }
        }
    }
}

// --- 简单的 Footer 组件 ---
@Composable
fun LoadingFooter() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        CircularProgressIndicator(
            modifier = Modifier
                .align(Alignment.Center)
                .size(24.dp)
        )
    }
}

@Composable
fun ErrorFooter(onRetry: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Button(onClick = onRetry, modifier = Modifier.align(Alignment.Center)) {
            Text("点击重试")
        }
    }
}

@Composable
fun FeedLoading(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            modifier = modifier.fillMaxSize(),
            text = "Loading...",
            fontSize = TextUnit(40f, TextUnitType.Sp)
        )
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
fun RecommentBookCard(item: UiItem.RecommendationItem) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.LightGray)
    ) {
        val book = item.bookBean
        val text = "${book.title}${book.id}"
        Text(text = text, modifier = Modifier.padding(16.dp))
    }
}
