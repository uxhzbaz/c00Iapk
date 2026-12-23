package com.example.c001apk.util

import android.annotation.SuppressLint
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.fragment.app.FragmentActivity
import com.bumptech.glide.Glide
import com.bumptech.glide.load.model.GlideUrl
import com.bumptech.glide.load.model.LazyHeaders
import com.example.c001apk.R
import com.example.c001apk.constant.Constants.USER_AGENT
import com.example.c001apk.ui.others.LivePhotoPlayerActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.WeakHashMap

/**
 * 在 Mojito 图片查看器上叠加「实况」按钮。
 *
 * 查看器打开 / 翻页时调用 [show]：下载当前原图（Mojito 已缓存，命中即返回），
 * 探测是否为 Motion Photo；是则在右下角挂一个「▶ 实况」胶囊，点击播放内嵌视频。
 * 查看器关闭时调用 [hide] 移除。
 */
object LivePhotoOverlay {

    private const val TAG = "live_photo_chip"

    /** 记录每个 Activity 最近一次请求的原图地址，用于丢弃过期的异步结果 */
    private val pending = WeakHashMap<FragmentActivity, String>()

    fun show(activity: FragmentActivity, originUrl: String) {
        pending[activity] = originUrl
        val url = originUrl.http2https
        CoroutineScope(Dispatchers.IO).launch {
            val file = runCatching {
                val glideUrl = GlideUrl(
                    url, LazyHeaders.Builder().addHeader("User-Agent", USER_AGENT).build()
                )
                Glide.with(activity).downloadOnly().load(glideUrl).submit().get()
            }.getOrNull()

            val video = file?.let { LivePhotoUtils.extractVideo(activity, it) }

            withContext(Dispatchers.Main) {
                // 已翻页 / 已关闭 / 结果过期则不处理
                if (activity.isFinishing || activity.isDestroyed) return@withContext
                if (pending[activity] != originUrl) return@withContext
                if (video == null) {
                    hide(activity)
                    return@withContext
                }
                attachChip(activity, video)
            }
        }
    }

    fun hide(activity: FragmentActivity) {
        pending.remove(activity)
        content(activity)?.findViewWithTag<View>(TAG)?.let {
            (it.parent as? ViewGroup)?.removeView(it)
        }
    }

    @SuppressLint("SetTextI18n")
    private fun attachChip(activity: FragmentActivity, video: File) {
        val container = content(activity) ?: return
        // 先移除旧胶囊，避免翻页残留
        container.findViewWithTag<View>(TAG)?.let {
            (it.parent as? ViewGroup)?.removeView(it)
        }
        val chip = TextView(activity).apply {
            tag = TAG
            text = "▶ 实况"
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
                    putExtra("path", video.absolutePath)
                }
            }
        }
        container.addView(chip)
    }

    private fun content(activity: FragmentActivity): FrameLayout? =
        activity.findViewById(android.R.id.content)
}
