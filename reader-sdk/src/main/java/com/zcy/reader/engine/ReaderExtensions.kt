package com.zcy.reader.engine

import android.content.res.Resources
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.WindowManager

val screenWidth: Int
    get() = Resources.getSystem().displayMetrics.widthPixels

val screenHeight: Int
    get() = Resources.getSystem().displayMetrics.heightPixels

val WindowManager.screenPair: Pair<Int, Int>
    get() {
        val displayMetrics = DisplayMetrics()
        defaultDisplay.getRealMetrics(displayMetrics)
        return Pair(displayMetrics.widthPixels, displayMetrics.heightPixels)
    }

fun Float.dpToPx(): Float = TypedValue.applyDimension(
    TypedValue.COMPLEX_UNIT_DIP, this, Resources.getSystem().displayMetrics
)

fun Int.dpToPx(): Int = TypedValue.applyDimension(
    TypedValue.COMPLEX_UNIT_DIP, this.toFloat(), Resources.getSystem().displayMetrics
).toInt()

fun Int.pxToDp(): Int {
    val metrics = Resources.getSystem().displayMetrics
    return (this / metrics.density).toInt()
}

fun Float.spToPx(): Float = TypedValue.applyDimension(
    TypedValue.COMPLEX_UNIT_SP, this, Resources.getSystem().displayMetrics
)

val Int.notMinus
    get() = this.let { if (it < 0) 0 else it }

val Float.notMinus
    get() = this.let { if (it < 0f) 0f else it }
