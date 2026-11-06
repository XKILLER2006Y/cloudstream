package com.lagradost.cloudstream3.ui.player

import android.graphics.Paint
import android.text.TextPaint
import android.text.style.CharacterStyle
import androidx.annotation.ColorInt
import androidx.annotation.Px

// source: https://github.com/androidx/media/pull/1840
class OutlineSpan(
    @Px val outlineWidth: Float,
    @ColorInt val edgeColor: Int? = null
) : CharacterStyle() {
    override fun updateDrawState(tp: TextPaint?) {
        tp?.let {
            it.style = Paint.Style.STROKE
            it.strokeWidth = outlineWidth
            if (edgeColor != null) {
                it.color = edgeColor
            }
        }
    }
}