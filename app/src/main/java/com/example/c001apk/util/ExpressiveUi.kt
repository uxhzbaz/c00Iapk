package com.example.c001apk.util

import android.graphics.drawable.GradientDrawable
import android.view.MotionEvent
import android.view.View

object ExpressiveUi {

    fun segmentedBackground(
        position: Int,
        count: Int,
        color: Int,
        outerRadiusPx: Float,
        innerRadiusPx: Float
    ): GradientDrawable {
        val top = if (position == 0) outerRadiusPx else innerRadiusPx
        val bottom = if (position == count - 1) outerRadiusPx else innerRadiusPx
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadii = floatArrayOf(top, top, top, top, bottom, bottom, bottom, bottom)
            setColor(color)
        }
    }

    fun pressAnimation(view: View) {
        view.setOnTouchListener { target, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN ->
                    target.animate().scaleX(0.97f).scaleY(0.97f).setDuration(120).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    target.animate().scaleX(1f).scaleY(1f).setDuration(160).start()
            }
            false
        }
    }
}
