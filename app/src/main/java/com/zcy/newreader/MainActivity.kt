package com.zcy.newreader

import android.widget.Toast
import androidx.activity.viewModels
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import com.zcy.newreader.data.AppChapterLoader
import com.zcy.newreader.ui.viewmodel.ShortViewModel
import com.zcy.reader.event.ReaderEvent
import com.zcy.reader.model.Chapter
import com.zcy.reader.model.ChapterContentLoader
import com.zcy.reader.model.ParagraphComment
import com.zcy.reader.template.AbsReaderActivity
import kotlin.random.Random

class MainActivity : AbsReaderActivity() {
    private val shortViewModel: ShortViewModel by viewModels()

    override fun onCreateChapters(): List<Chapter> {
        return (1..10000).map { index ->
            Chapter(
                id = "${index + 10000}",
                title = "滕王阁序第${index}章",
                index = index,
                paragraphCommentInfo = listOf(
                    ParagraphComment(
                        paragraphIndex = 0,
                        myCount = Random.nextInt(0, 5),
                        totalCount = Random.nextInt(1, 20),
                        authorCommented = Random.nextBoolean(),
                    )
                ),
                commentedSentenceIndices = (1..Random.nextInt(0, 8))
                    .map { Random.nextInt(0, 60) }
                    .toSet(),
            )
        }
    }

    override fun onCreateChapterLoader(): ChapterContentLoader {
        return AppChapterLoader(shortViewModel.repository)
    }

    override fun onReaderEvent(event: ReaderEvent) {
        when (event) {
            is ReaderEvent.SentenceTap -> {
                Toast.makeText(this, "句评: ${event.textChar.char}", Toast.LENGTH_SHORT).show()
            }

            is ReaderEvent.BubbleTap -> {
                Toast.makeText(
                    this,
                    "段落评: ${event.paragraphComment.paragraphIndex}",
                    Toast.LENGTH_SHORT,
                ).show()
            }

            is ReaderEvent.SelectionChanged -> {
                Toast.makeText(this, "选中: ${event.info}", Toast.LENGTH_SHORT).show()
            }

            is ReaderEvent.EmptyAreaTap -> {
//                readerViewModel.toggleSettings()
            }
        }
    }

    override fun onCreateFloatingActionButton(): @Composable (() -> Unit) = {
        FloatingActionButton(onClick = { readerViewModel.toggleSettings() }) {
            Icon(
                if (readerViewModel.settingState()) Icons.Default.Add else Icons.Default.Settings,
                contentDescription = if (readerViewModel.settingState()) "关闭设置" else "打开设置",
            )
        }
    }
}
