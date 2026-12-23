package com.example.c001apk.ui.others

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import android.widget.VideoView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.c001apk.logic.repository.NetworkRepo
import com.example.c001apk.util.LivePhotoUtils
import com.example.c001apk.util.dp
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@AndroidEntryPoint
class LivePhotoPlayerActivity : AppCompatActivity() {

    @Inject
    lateinit var networkRepo: NetworkRepo

    private var videoView: VideoView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val picUrl = intent.getStringExtra("picUrl")
        val liveId = intent.getStringExtra("liveId")
        if (picUrl.isNullOrEmpty() || liveId.isNullOrEmpty()) {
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
            setOnPreparedListener { mp ->
                mp.isLooping = true
                start()
            }
            setOnErrorListener { _, what, extra ->
                Toast.makeText(this@LivePhotoPlayerActivity, "实况视频播放失败($what/$extra)", Toast.LENGTH_SHORT).show()
                true
            }
            setOnClickListener { finish() }
        }
        root.addView(videoView)

        val progress = ProgressBar(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        }
        root.addView(progress)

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

        lifecycleScope.launch {
            val videoUrl = withContext(Dispatchers.IO) {
                networkRepo.getLivePhotoVideoUrl(LivePhotoUtils.resolverPicUrl(picUrl), liveId)
            }
            progress.visibility = android.view.View.GONE
            if (videoUrl.isNullOrEmpty()) {
                Toast.makeText(this@LivePhotoPlayerActivity, "未能解析实况视频地址", Toast.LENGTH_SHORT).show()
                finish()
                return@launch
            }
            videoView?.setVideoPath(videoUrl)
        }
    }

    override fun onDestroy() {
        videoView?.stopPlayback()
        videoView = null
        super.onDestroy()
    }
}
