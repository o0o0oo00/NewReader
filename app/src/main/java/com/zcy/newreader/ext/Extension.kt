package com.zcy.newreader.ext

import android.content.res.Resources
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.WindowManager

val screenWidth: Int
    get() = Resources.getSystem().displayMetrics.widthPixels
val screenHeight: Int//不包含 system bar
    get() = Resources.getSystem().displayMetrics.heightPixels

///////////////////////////////////////////////////////////////////////////
// navigation bar
///////////////////////////////////////////////////////////////////////////
fun getNavBarHeight(): Int {
    val res = Resources.getSystem()
    val resourceId = res.getIdentifier("navigation_bar_height", "dimen", "android")
    return if (resourceId != 0) {
        res.getDimensionPixelSize(resourceId)
    } else {
        0
    }
}

val WindowManager.screenPair: Pair<Int, Int>
    get() {
        val displayMetrics = DisplayMetrics()
        defaultDisplay.getRealMetrics(displayMetrics)
        val screenWidth = displayMetrics.widthPixels
        val screenHeight = displayMetrics.heightPixels
        return Pair(screenWidth, screenHeight)
    }

fun Float.dpToPx(): Float = TypedValue.applyDimension(
    TypedValue.COMPLEX_UNIT_DIP, this, Resources.getSystem().displayMetrics
)
fun Int.dpToPx(): Int = TypedValue.applyDimension(
    TypedValue.COMPLEX_UNIT_DIP, this.toFloat(), Resources.getSystem().displayMetrics
).toInt()

fun Float.pxToDp(): Float {
    val metrics = Resources.getSystem().displayMetrics
    return this / metrics.density
}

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