package com.zcy.newreader.ui.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.map
import com.zcy.newreader.ui.UiItem
import com.zcy.newreader.ui.composable.text.createTextLines
import com.zcy.newreader.ui.composable.text.splitChapter
import com.zcy.newreader.ui.theme.ReaderTextConfig
import com.zcy.newreader.ui.viewmodel.repository.ShortRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class ShortViewModel(val repository: ShortRepository = ShortRepository()) : ViewModel() {

    var textLayoutConfig: ReaderTextConfig by mutableStateOf(ReaderTextConfig(5))

    // --- 1. 主要内容 (保持简单 StateFlow) ---
    private val _contentState =
        MutableStateFlow<ShortLoadState<UiItem.ContentItem>>(ShortLoadState.Loading)
    val contentState: StateFlow<ShortLoadState<UiItem.ContentItem>> = _contentState.asStateFlow()

    private val _campaignsState =
        MutableStateFlow<ShortLoadState<List<UiItem.CampaignsItem>>>(ShortLoadState.Idle)
    val campaignsState: StateFlow<ShortLoadState<List<UiItem.CampaignsItem>>> =
        _campaignsState.asStateFlow()

    // --- 2. 推荐列表 (改为 PagingData Flow) ---
    val recommendationFlow: Flow<PagingData<UiItem.RecommendationItem>> = repository
        .getRecommendationsPager()
        .cachedIn(viewModelScope)
        .map { pagingData ->
            pagingData.map { entity ->
                UiItem.RecommendationItem(entity)
            }
        }

    private var rawParagraphs: List<String> = emptyList()

    init {
        loadContent()
    }

    fun updateTextConfig(index: Int) {
        textLayoutConfig = ReaderTextConfig(index)
    }

    fun reloadContent() {
        if (rawParagraphs.isNotEmpty()) {
            viewModelScope.launch {
                val textlines = createTextLines(rawParagraphs, textLayoutConfig)
                _contentState.value = ShortLoadState.Success(UiItem.ContentItem(textlines))
            }
        }
    }

    private fun loadContent() {
        viewModelScope.launch {
            _contentState.value = ShortLoadState.Loading
            try {
                val contents = repository.getContents().let {
                    val paragraphs = it.content.splitChapter()
                    rawParagraphs = paragraphs
                    val textlines = createTextLines(paragraphs, textLayoutConfig)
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

sealed class ShortLoadState<out T> {
    object Loading : ShortLoadState<Nothing>()
    object Idle : ShortLoadState<Nothing>()
    data class Success<T>(val data: T) : ShortLoadState<T>()
    data class Error(val msg: String) : ShortLoadState<Nothing>()
}
