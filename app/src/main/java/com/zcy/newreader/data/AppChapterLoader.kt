package com.zcy.newreader.data

import com.zcy.newreader.ui.viewmodel.repository.ShortRepository
import com.zcy.reader.model.ChapterContentLoader

/**
 * App 层的章节内容加载器
 * 使用现有的 ShortRepository 来获取正文
 */
class AppChapterLoader(private val repository: ShortRepository) : ChapterContentLoader {
    override suspend fun load(chapterId: String): String {
        val bean = repository.getContents(chapterId)
        return bean.content
    }
}
