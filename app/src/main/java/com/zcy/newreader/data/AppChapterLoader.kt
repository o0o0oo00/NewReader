package com.zcy.newreader.data

import com.zcy.newreader.ui.viewmodel.repository.ShortRepository
import com.zcy.reader.model.Chapter
import com.zcy.reader.model.ChapterContentLoader

/**
 * App 层的章节内容加载器
 * 使用现有的 ShortRepository 来获取正文
 */
class AppChapterLoader(private val repository: ShortRepository) : ChapterContentLoader {
    override suspend fun load(chapterId: String): Chapter {
        val chapter = repository.getContents(chapterId)
        return convertToChapter(chapter)
    }

    fun convertToChapter(chapter: BookChapter): Chapter {
        return Chapter(
            id = chapter.cid,
            title = chapter.title,
            content = chapter.content,
        )
    }
}
