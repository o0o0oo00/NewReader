package com.zcy.newreader.data

import com.zcy.newreader.ui.viewmodel.repository.ShortRepository
import com.zcy.reader.model.Chapter
import com.zcy.reader.model.ChapterContentLoader
import com.zcy.reader.model.ParagraphComment
import kotlin.random.Random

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
        // 按段落数生成随机段评
        val paragraphs = chapter.content.split("\n")
        val paragraphComments = paragraphs.indices
            .filter { Random.nextInt(5) == 0 }  // 约 1/5 的段落有段评
            .map { paraIdx ->
                ParagraphComment(
                    paragraphIndex = paraIdx,
                    myCount = Random.nextInt(0, 4),
                    totalCount = Random.nextInt(1, 15),
                    authorCommented = Random.nextBoolean(),
                )
            }

        // 生成随机句评（总句子数按 60 估算）
        val commentedSentences = (1..Random.nextInt(0, 6))
            .map { Random.nextInt(0, 60) }
            .toSet()

        return Chapter(
            id = chapter.cid,
            title = chapter.title,
            index = 0,
            content = chapter.content,
            paragraphCommentInfo = paragraphComments,
            commentedSentenceIndices = commentedSentences,
        )
    }
}
