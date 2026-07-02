package com.zcy.reader.engine

import android.content.Context

/**
 * Android 平台的屏幕信息实现
 */
class AndroidScreenInfoProvider(
    private val context: Context,
) : ScreenInfoProvider {
    override val screenWidthPx: Int
        get() = context.resources.displayMetrics.widthPixels
}
