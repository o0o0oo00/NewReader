package com.zcy.reader.engine

import androidx.compose.runtime.Composable

/**
 * 取得当前平台的文本测量器。
 * Android 走 StaticLayout/TextPaint，Desktop（以及后续的 iOS/Web）走 Compose TextMeasurer。
 */
@Composable
internal expect fun rememberReaderTextMeasurer(): TextMeasurer
