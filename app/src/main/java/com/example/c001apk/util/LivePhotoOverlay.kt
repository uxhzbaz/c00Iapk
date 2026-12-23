package com.example.c001apk.util

import android.annotation.SuppressLint
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.fragment.app.FragmentActivity
import com.example.c001apk.R
import com.example.c001apk.ui.others.LivePhotoPlayerActivity

object LivePhotoOverlay {

    private const val TAG = "live_photo_chip"

    fun show(activity: FragmentActivity, originUrl: String, liveId: String?) {
        hide(activity)
        if (!LivePhotoUtils.isLivePhotoUrl(originUrl) || liveId.isNullOrEmpty()) return
        attachChip(activity, originUrl, liveId)
    }

    fun hide(activity: FragmentActivity) {
        content(activity)?.findViewWithTag<View>(TAG)?.let {
            (it.parent as? ViewGroup)?.removeView(it)
        }
    }

    @SuppressLint("SetTextI18n")
    private fun attachChip(activity: FragmentActivity, picUrl: String, liveId: String) {
        val container = content(activity) ?: return
        container.findViewWithTag<View>(TAG)?.let {
            (it.parent as? ViewGroup)?.removeView(it)
        }
        val chip = TextView(activity).apply {
            tag = TAG
            text = "实况"
            setTextColor(Color.WHITE)
            textSize = 13f
            setBackgroundResource(R.drawable.bg_live_photo)
            setPadding(16.dp, 8.dp, 16.dp, 8.dp)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.END
            ).apply {
                rightMargin = 20.dp
                bottomMargin = 48.dp
            }
            setOnClickListener {
                IntentUtil.startActivity<LivePhotoPlayerActivity>(activity) {
                    putExtra("picUrl", picUrl)
                    putExtra("liveId", liveId)
                }
            }
        }
        container.addView(chip)
    }

    private fun content(activity: FragmentActivity): FrameLayout? =
        activity.findViewById(android.R.id.content)
}
