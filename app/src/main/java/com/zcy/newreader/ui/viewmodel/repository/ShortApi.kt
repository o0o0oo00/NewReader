package com.zcy.newreader.ui.viewmodel.repository

import com.zcy.newreader.data.BookBean
import kotlinx.coroutines.delay

class ShortApi {
    suspend fun getContents(): BookBean {
        delay(1000)
        return BookBean("origin", "标题", "书内容")
    }

    suspend fun getCampaigns(): List<String> {
        delay(800)
        return listOf("春季大促", "新品首发", "会员专享", "积分兑换", "限时秒杀")
    }

    suspend fun getRecommendations(page: Int): List<BookBean> {
        delay(1500)
        return (0..9).map {
            BookBean("${page * 10 + it}", "哈哈哈标题", "内容Content")
        }
    }
}