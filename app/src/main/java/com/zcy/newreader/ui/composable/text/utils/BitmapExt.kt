package com.zcy.newreader.ui.composable.text.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.toColorInt
import com.zcy.newreader.R
import com.zcy.newreader.ext.dpToPx

fun getVectorBitmap(
    context: Context,
    totalCount: Int,
    meCount: Int
): Bitmap? {
    if (totalCount == 0) return null
//    val text = "99"
    val drawableId = if (meCount == 0) {
        R.drawable.img_bubble_default17
    } else {
        R.drawable.img_bubble_green17
    }
    val res =
        ResourcesCompat.getDrawable(context.resources, drawableId, null) ?: BitmapDrawable()
    res.colorFilter
    val bitmap = createBitmap(res.intrinsicWidth, res.intrinsicHeight)
    val countPaint = TextPaint().apply {
//        textSize = when (contentTextPaint.textSize) {
//            15.dpf -> 8.dpf
//            17.dpf -> 9.dpf
//            else -> 10.dpf
//        }
        textSize = 9.dpToPx().toFloat()
        color = (if (meCount != 0) "#38BA8F" else "#33000000").toColorInt()
    }
    val canvas = Canvas(bitmap)

    val x = canvas.width / 2f - (totalCount.toString().length * 0.25f * countPaint.textSize)
    val baseLine =
        canvas.height / 2f + (countPaint.textSize / 3f) + if (meCount > 0) 2.dpToPx()
            .toFloat() else 0f
    canvas.drawText(totalCount.toString(), x, baseLine, countPaint)
    res.setBounds(0, 0, canvas.width, canvas.height)
    res.draw(canvas)
    return bitmap
}