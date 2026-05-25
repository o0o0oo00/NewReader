package com.zcy.reader.state

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.zcy.reader.config.ReaderConfig
import com.zcy.reader.config.ReaderTextConfig

/**
 * 阅读器设置 ViewModel
 * 管理所有用户可调设置项的状态，与业务数据 ViewModel 分离。
 *
 * 使用方式：
 * ```kotlin
 * val readerViewModel: ReaderViewModel = viewModel()
 * ReaderSettingsPanel(
 *     config = readerViewModel.config,
 *     onConfigChange = { readerViewModel.updateConfig(it) }
 * )
 * ```
 */
class ReaderViewModel(application: Application) : AndroidViewModel(application) {

    private var isShowSettings by mutableStateOf(false)

    fun toggleSettings() {
        isShowSettings = !isShowSettings
    }

    fun settingState() = isShowSettings

    /** 统一配置，包含主题/字号/间距/阅读模式等所有设置 */
    var config: ReaderConfig by mutableStateOf(ReaderConfig())
        private set

    /** 便捷访问：文字排版配置 */
    val textConfig: ReaderTextConfig
        get() = config.textConfig

    fun updateConfig(newConfig: ReaderConfig) {
        config = newConfig
    }

    fun updateTextConfig(fontSizeIndex: Int) {
        config = config.copy(
            textConfig = config.textConfig.copy(fontSizeIndex = fontSizeIndex)
        )
    }

    fun updateSpacingLevel(level: Int) {
        config = config.copy(
            textConfig = config.textConfig.copy(spacingLevel = level)
        )
    }
}
