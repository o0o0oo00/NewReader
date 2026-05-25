package com.zcy.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed

fun Modifier.onClick(
    durationMillis: Long = 500L,
    onClick: () -> Unit
) = composed {
    // 记录上一次点击的时间戳
    var lastClickTime by remember { mutableLongStateOf(0L) }

    this.then(
        Modifier.clickable(
            // 去掉水波纹/阴影
            interactionSource = remember { MutableInteractionSource() },
            indication = null
        ) {
            // 防抖逻辑
            val currentTime = System.currentTimeMillis()
            if (currentTime - lastClickTime >= durationMillis) {
                onClick()
                lastClickTime = currentTime
            }
        }
    )
}