package com.example.c001apk.ui.others

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.VideoView
import androidx.appcompat.app.AppCompatActivity
import com.example.c001apk.util.dp

/**
 * 实况照片内嵌视频播放器。
 * 全屏黑底，居中循环播放拆出的 MP4；点击任意处关闭。
 */
class LivePhotoPlayerActivity : AppCompatActivity() {

    private var videoView: VideoView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val path = intent.getStringExtra("path")
        if (path.isNullOrEmpty()) {
            finish()
            return
        }

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        videoView = VideoView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
                Gravity.CENTER
            )
            setVideoPath(path)
            setOnPreparedListener { mp ->
                mp.isLooping = true
                start()
            }
            setOnErrorListener { _, _, _ ->
                finish()
                true
            }
        }
        root.addView(videoView)

        val hint = TextView(this).apply {
            text = "实况照片 · 点击关闭"
            setTextColor(Color.parseColor("#B3FFFFFF"))
            textSize = 12f
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            ).apply { bottomMargin = 32.dp }
        }
        root.addView(hint)

        root.setOnClickListener { finish() }

        setContentView(root)
    }

    override fun onDestroy() {
        videoView?.stopPlayback()
        videoView = null
        super.onDestroy()
    }
}
