package com.zcy.reader.state

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.zcy.reader.config.LongPressAction
import com.zcy.reader.config.PageFlipAnimation
import com.zcy.reader.config.ReaderConfig
import com.zcy.reader.config.ReaderTextConfig
import com.zcy.reader.config.ReaderThemeType
import com.zcy.reader.config.ReadingMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.readerDataStore: DataStore<Preferences> by preferencesDataStore(name = "reader_prefs")

class ReaderPrefs(private val context: Context) {

    private object Keys {
        val chapterIndex = intPreferencesKey("chapter_index")
        val itemIndex = intPreferencesKey("item_index")
        val themeIndex = intPreferencesKey("theme_index")
        val fontSizeIndex = intPreferencesKey("font_size_index")
        val readingModeIndex = intPreferencesKey("reading_mode_index")
        val longPressActionIndex = intPreferencesKey("long_press_action_index")
        val pageFlipAnimationIndex = intPreferencesKey("page_flip_animation_index")
        val autoScrollSpeed = intPreferencesKey("auto_scroll_speed")
        val showProgress = intPreferencesKey("show_progress")
        val traditionalChinese = intPreferencesKey("traditional_chinese")
        val topFixedPaddingDp = intPreferencesKey("top_fixed_padding_dp")
        val bottomAdPaddingDp = intPreferencesKey("bottom_ad_padding_dp")
    }

    suspend fun savePosition(chapterIndex: Int, itemIndex: Int) {
        context.readerDataStore.edit { prefs ->
            prefs[Keys.chapterIndex] = chapterIndex
            prefs[Keys.itemIndex] = itemIndex
        }
    }

    suspend fun loadPosition(): Pair<Int, Int> {
        val prefs = context.readerDataStore.data.first()
        return (prefs[Keys.chapterIndex] ?: 0) to (prefs[Keys.itemIndex] ?: 0)
    }

    suspend fun saveConfig(config: ReaderConfig) {
        context.readerDataStore.edit { prefs ->
            prefs[Keys.themeIndex] = config.theme.ordinal
            prefs[Keys.fontSizeIndex] = config.textConfig.fontSizeIndex
            prefs[Keys.readingModeIndex] = config.readingMode.ordinal
            prefs[Keys.longPressActionIndex] = config.longPressAction.ordinal
            prefs[Keys.pageFlipAnimationIndex] = config.pageFlipAnimation.ordinal
            prefs[Keys.autoScrollSpeed] = config.autoScrollSpeed
            prefs[Keys.showProgress] = if (config.showProgress) 1 else 0
            prefs[Keys.traditionalChinese] = if (config.traditionalChinese) 1 else 0
            prefs[Keys.topFixedPaddingDp] = config.topFixedPaddingDp
            prefs[Keys.bottomAdPaddingDp] = config.bottomAdPaddingDp
        }
    }

    suspend fun loadConfig(): ReaderConfig {
        val prefs = context.readerDataStore.data.first()
        return ReaderConfig(
            theme = ReaderThemeType.entries.getOrElse(prefs[Keys.themeIndex] ?: 0) { ReaderThemeType.LIGHT },
            textConfig = ReaderTextConfig(
                fontSizeIndex = prefs[Keys.fontSizeIndex] ?: 5,
            ),
            readingMode = ReadingMode.entries.getOrElse(prefs[Keys.readingModeIndex] ?: 0) { ReadingMode.VERTICAL_SCROLL },
            longPressAction = LongPressAction.entries.getOrElse(prefs[Keys.longPressActionIndex] ?: 0) { LongPressAction.PARAGRAPH },
            pageFlipAnimation = PageFlipAnimation.entries.getOrElse(prefs[Keys.pageFlipAnimationIndex] ?: 0) { PageFlipAnimation.SLIDE },
            autoScrollSpeed = prefs[Keys.autoScrollSpeed] ?: 0,
            showProgress = (prefs[Keys.showProgress] ?: 1) == 1,
            traditionalChinese = (prefs[Keys.traditionalChinese] ?: 0) == 1,
            topFixedPaddingDp = prefs[Keys.topFixedPaddingDp] ?: 0,
            bottomAdPaddingDp = prefs[Keys.bottomAdPaddingDp] ?: 0,
        )
    }
}
