package com.zcy.newreader.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zcy.newreader.ui.viewmodel.repository.ShortRepository
import kotlinx.coroutines.launch

class ShortViewModel(val repository: ShortRepository = ShortRepository()) : ViewModel() {

//    // --- 1. 主要内容 (保持简单 StateFlow) ---
//    private val _contentState =
//        MutableStateFlow<ShortLoadState<UiItem.ContentItem>>(ShortLoadState.Loading)
//

    init {
        loadContent()
    }

    private fun loadContent() {
//        viewModelScope.launch {
//            _contentState.value = ShortLoadState.Loading
//            try {
//                loadCampaigns()
//            } catch (e: Exception) {
//                _contentState.value = ShortLoadState.Error(e.message ?: "Error")
//            }
//        }
    }

    private fun loadCampaigns() {
        viewModelScope.launch {

        }
    }
}

sealed class ShortLoadState<out T> {
    object Loading : ShortLoadState<Nothing>()
    object Idle : ShortLoadState<Nothing>()
    data class Success<T>(val data: T) : ShortLoadState<T>()
    data class Error(val msg: String) : ShortLoadState<Nothing>()
}
