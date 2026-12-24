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
import java.util.Collections
import java.util.WeakHashMap

object LivePhotoOverlay {

    private const val TAG = "live_photo_chip"

    private val autoPlayed = Collections.newSetFromMap(WeakHashMap<FragmentActivity, Boolean>())

    fun show(activity: FragmentActivity, originUrl: String, liveId: String?) {
        removeChip(activity)
        if (!LivePhotoUtils.isLivePhotoUrl(originUrl) || liveId.isNullOrEmpty()) return
        val chip = attachChip(activity, originUrl, liveId)
        if (autoPlayed.add(activity)) {
            chip.postDelayed({
                if (chip.isAttachedToWindow && !activity.isFinishing && !activity.isDestroyed) {
                    openPlayer(activity, originUrl, liveId)
                }
            }, 250)
        }
    }

    fun hide(activity: FragmentActivity) {
        removeChip(activity)
        autoPlayed.remove(activity)
    }

    private fun openPlayer(activity: FragmentActivity, picUrl: String, liveId: String) {
        IntentUtil.startActivity<LivePhotoPlayerActivity>(activity) {
            putExtra("picUrl", picUrl)
            putExtra("liveId", liveId)
        }
    }

    private fun removeChip(activity: FragmentActivity) {
        content(activity)?.findViewWithTag<View>(TAG)?.let {
            (it.parent as? ViewGroup)?.removeView(it)
        }
    }

    @SuppressLint("SetTextI18n")
    private fun attachChip(activity: FragmentActivity, picUrl: String, liveId: String): TextView {
        val container = content(activity) ?: return TextView(activity)
        removeChip(activity)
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
            setOnClickListener { openPlayer(activity, picUrl, liveId) }
        }
        container.addView(chip)
        return chip
    }

    private fun content(activity: FragmentActivity): FrameLayout? =
        activity.findViewById(android.R.id.content)
}
