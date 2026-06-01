package com.zcy.newreader.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zcy.newreader.ui.UiItem
import com.zcy.newreader.ui.viewmodel.repository.ShortRepository
import com.zcy.reader.model.BookChapter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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


    init {
        loadContent()
    }

    private fun loadContent() {
        viewModelScope.launch {
            _contentState.value = ShortLoadState.Loading
            try {
                val bean = repository.getContents()
                val chapter = BookChapter(bean.id, bean.title, bean.content)
                _contentState.value = ShortLoadState.Success(UiItem.ContentItem(chapter))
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
