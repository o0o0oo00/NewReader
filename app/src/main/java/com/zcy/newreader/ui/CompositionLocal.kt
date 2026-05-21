package com.zcy.newreader.ui

import androidx.compose.runtime.compositionLocalOf
import com.zcy.newreader.ui.theme.LightImageScheme
import com.zcy.newreader.ui.theme.LightReadingColorScheme

val LocalReadingImageScheme = compositionLocalOf { LightImageScheme }

val LocalColorScheme = compositionLocalOf { LightReadingColorScheme }

val LocalScreenPair = compositionLocalOf { Pair(0, 0) }
