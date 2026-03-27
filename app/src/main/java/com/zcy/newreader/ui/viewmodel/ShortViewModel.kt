package com.zcy.newreader.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zcy.newreader.ui.data.UiItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class FeedViewModel : ViewModel() {

    // 内容状态
    private val _contentState = MutableStateFlow<LoadState<List<UiItem.ContentItem>>>(LoadState.Loading)
    val contentState: StateFlow<LoadState<List<UiItem.ContentItem>>> = _contentState.asStateFlow()

    // 推荐状态
    private val _recState = MutableStateFlow<LoadState<List<UiItem.RecommendationItem>>>(LoadState.Idle) // 初始为 Idle，不主动加载
    val recState: StateFlow<LoadState<List<UiItem.RecommendationItem>>> = _recState.asStateFlow()

    init {
        // 1. 页面进入，立即请求内容
        loadContent()
    }

    private fun loadContent() {
        viewModelScope.launch {
            _contentState.value = LoadState.Loading
            try {
                // 模拟网络请求
                delay(1000)
                val data = listOf(
                    UiItem.ContentItem("1",  "这是核心内容..."),
                    UiItem.ContentItem("2",  "这是核心内容...")
                )
                _contentState.value = LoadState.Success(data)

                // 2. 【关键点】内容加载成功后，再触发推荐请求
                loadRecommendations()

            } catch (e: Exception) {
                _contentState.value = LoadState.Error(e.message ?: "Unknown error")
            }
        }
    }

    private fun loadRecommendations() {
        viewModelScope.launch {
            _recState.value = LoadState.Loading
            try {
                // 模拟网络请求 (可能比内容慢)
                delay(2000)
                val data = listOf(
                    UiItem.RecommendationItem("r1", "相关推荐 A"),
                    UiItem.RecommendationItem("r2", "相关推荐 B")
                )
                _recState.value = LoadState.Success(data)
            } catch (e: Exception) {
                // 推荐失败不影响主内容，可以设为空或错误态
                _recState.value = LoadState.Success(emptyList())
            }
        }
    }
}

// 辅助密封类表示加载状态
sealed class LoadState<out T> {
    object Loading : LoadState<Nothing>()
    object Idle : LoadState<Nothing>() // 尚未开始
    data class Success<T>(val data: T) : LoadState<T>()
    data class Error(val msg: String) : LoadState<Nothing>()
}