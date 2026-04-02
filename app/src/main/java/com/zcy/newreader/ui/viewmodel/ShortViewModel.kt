package com.zcy.newreader.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.map
import com.zcy.newreader.ui.UiItem
import com.zcy.newreader.ui.composable.text.createTextLines
import com.zcy.newreader.ui.composable.text.splitChapter
import com.zcy.newreader.ui.viewmodel.repository.ShortRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class ShortViewModel(val repository: ShortRepository = ShortRepository()) : ViewModel() {

    // --- 1. 主要内容 (保持简单 StateFlow) ---
    private val _contentState =
        MutableStateFlow<ShortLoadState<UiItem.ContentItem>>(ShortLoadState.Loading)
    val contentState: StateFlow<ShortLoadState<UiItem.ContentItem>> = _contentState.asStateFlow()

    private val _campaignsState =
        MutableStateFlow<ShortLoadState<List<UiItem.CampaignsItem>>>(ShortLoadState.Idle)
    val campaignsState: StateFlow<ShortLoadState<List<UiItem.CampaignsItem>>> =
        _campaignsState.asStateFlow()

    // --- 2. 推荐列表 (改为 PagingData Flow) ---
    // cachedIn: 确保在 ViewModel 作用域内缓存数据，屏幕旋转不丢失
    val recommendationFlow: Flow<PagingData<UiItem.RecommendationItem>> = repository
        .getRecommendationsPager()
        .cachedIn(viewModelScope)
        // 在 Flow 中将 Entity 转换为 UI 模型
        .map { pagingData ->
            pagingData.map { entity ->
                UiItem.RecommendationItem(entity)
            }
        }

    init {
        loadContent()
    }

    private fun loadContent() {
        viewModelScope.launch {
            _contentState.value = ShortLoadState.Loading
            try {
                val contents = repository.getContents().let {
                    val paragraphs = it.content.splitChapter()
                    val textlines = createTextLines(paragraphs, it)
                    UiItem.ContentItem(textlines)
                }
                _contentState.value = ShortLoadState.Success(contents)
                loadCampaigns()
            } catch (e: Exception) {
                _contentState.value = ShortLoadState.Error(e.message ?: "Error")
            }
        }
    }

    private fun loadCampaigns() {
        viewModelScope.launch {
            _campaignsState.value = ShortLoadState.Loading
            try {
                val campaigns = repository.getCampaigns().map {
                    UiItem.CampaignsItem(it)
                }
                _campaignsState.value = ShortLoadState.Success(campaigns)
            } catch (e: Exception) {
                _campaignsState.value = ShortLoadState.Error(e.message ?: "Error")
            }
        }
    }
}

// 辅助密封类表示加载状态
sealed class ShortLoadState<out T> {
    object Loading : ShortLoadState<Nothing>()
    object Idle : ShortLoadState<Nothing>() // 尚未开始
    data class Success<T>(val data: T) : ShortLoadState<T>()
    data class Error(val msg: String) : ShortLoadState<Nothing>()
}