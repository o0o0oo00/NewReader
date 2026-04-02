package com.zcy.newreader.ui

import com.zcy.newreader.data.BookBean
import com.zcy.newreader.data.TextLine

sealed class UiItem {
    data class Title(val title: String) : UiItem()
    data class Label(val title: String) : UiItem()
    data class ContentItem(val textLines: List<TextLine>) : UiItem()
    data class CampaignsItem(val string: String) : UiItem()
    data class ImageItem(val imageUrl: String, val caption: String) : UiItem()

    // 推荐模块标题
    object RecommendationHeader : UiItem()

    // 推荐内容项
    data class RecommendationItem(val bookBean: BookBean) : UiItem()

    // 通用加载占位符 (用于内容还没回来时的坑位)
    object ContentLoadingPlaceholder : UiItem()

    // 通用加载占位符 (用于推荐还没回来时的坑位)
    object RecommendationLoadingPlaceholder : UiItem()

    // 错误提示
    data class ErrorItem(val message: String) : UiItem()
}