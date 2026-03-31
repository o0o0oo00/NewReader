package com.zcy.newreader.ui.viewmodel.repository

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.zcy.newreader.data.BookBean
import kotlinx.coroutines.flow.Flow

class FeedApi() {

}

class ShortRepository {
    // --- 主要内容：保持原样 (一次性加载) ---
//    private val api: FeedApi
    suspend fun getContents(): List<BookBean> {
        return listOf(1, 2, 3, 4, 5, 6, 7).map {
            BookBean("$it", "标题", "书")
        }
    }

    // --- 推荐列表：改造为 Pager ---
    fun getRecommendationsPager(): Flow<PagingData<BookBean>> {
        return Pager(
            config = PagingConfig(
                pageSize = 10,          // 每页加载 10 条
                enablePlaceholders = false // 关闭占位符，避免列表跳动
            ),
            pagingSourceFactory = {
                object : PagingSource<Int, BookBean>() {

                    // 加载数据的核心方法
                    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, BookBean> {
                        val page = params.key ?: 1 // 默认从第 1 页开始

                        return try {
                            // 调用 API 获取数据
                            val response = listOf(1, 2, 3, 4, 5).map {
                                BookBean("${page * 10 + it}", "哈哈哈标题", "内容Content")
                            }

                            LoadResult.Page(
                                data = response,
                                prevKey = if (page == 1) null else page - 1, // 上一页
                                nextKey = if (response.isEmpty()) null else page + 1 // 下一页 (如果没有数据则返回 null，停止加载)
                            )
                        } catch (e: Exception) {
                            LoadResult.Error(e)
                        }
                    }

                    // 告诉 Paging 如何刷新（通常返回 null 或当前 key）
                    override fun getRefreshKey(state: PagingState<Int, BookBean>): Int? {
                        return state.anchorPosition?.let { anchorPosition ->
                            state.closestPageToPosition(anchorPosition)?.prevKey?.plus(1)
                        }
                    }
                }
            }
        ).flow
    }
}