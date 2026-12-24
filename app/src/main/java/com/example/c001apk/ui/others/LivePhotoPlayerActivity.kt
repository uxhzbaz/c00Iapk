package com.example.c001apk.ui.others

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import android.widget.VideoView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.c001apk.logic.repository.NetworkRepo
import com.example.c001apk.util.LivePhotoUtils
import com.bumptech.glide.Glide
import com.example.c001apk.util.dp
import java.io.File
import java.net.URL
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
    private lateinit var progress: ProgressBar

    private var scale = 1f
    private var transX = 0f
    private var transY = 0f

    private lateinit var scaleDetector: ScaleGestureDetector
    private lateinit var gestureDetector: GestureDetector

    @SuppressLint("ClickableViewAccessibility")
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
            pivotX = 0f
            pivotY = 0f
            setOnPreparedListener { mp ->
                mp.isLooping = true
                mp.setVideoScalingMode(
                    android.media.MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT
                )
                start()
            }
            setOnInfoListener { _, what, _ ->
                if (what == android.media.MediaPlayer.MEDIA_INFO_BUFFERING_START) {
                    progress.visibility = View.VISIBLE
                } else if (what == android.media.MediaPlayer.MEDIA_INFO_BUFFERING_END) {
                    progress.visibility = View.GONE
                }
                true
            }
            setOnErrorListener { _, what, extra ->
                Toast.makeText(this@LivePhotoPlayerActivity, "实况视频播放失败($what/$extra)", Toast.LENGTH_SHORT).show()
                true
            }
        }
        val cover = ImageView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
                Gravity.CENTER
            )
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        root.addView(cover)
        Glide.with(this).load(picUrl).into(cover)
        root.addView(videoView)

        progress = ProgressBar(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        }
        root.addView(progress)

        val hint = TextView(this).apply {
            text = "实况照片 · 双指缩放 · 单击关闭"
            setTextColor(Color.parseColor("#B3FFFFFF"))
            textSize = 12f
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            ).apply { bottomMargin = 32.dp }
        }
        root.addView(hint)

        scaleDetector = ScaleGestureDetector(this, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val prev = scale
                scale = (scale * detector.scaleFactor).coerceIn(1f, 5f)
                val ratio = scale / prev
                transX = detector.focusX - (detector.focusX - transX) * ratio
                transY = detector.focusY - (detector.focusY - transY) * ratio
                applyTransform()
                return true
            }
        })

        gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (scale > 1f) {
                    resetZoom()
                } else {
                    finish()
                }
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (scale > 1f) {
                    resetZoom()
                } else {
                    val prev = scale
                    scale = 2.5f
                    val ratio = scale / prev
                    transX = e.x - (e.x - transX) * ratio
                    transY = e.y - (e.y - transY) * ratio
                    applyTransform()
                }
                return true
            }

            override fun onScroll(e1: MotionEvent?, e2: MotionEvent, distanceX: Float, distanceY: Float): Boolean {
                if (scaleDetector.isInProgress || scale <= 1f) return false
                transX -= distanceX
                transY -= distanceY
                applyTransform()
                return true
            }
        })

        root.setOnTouchListener { _, event ->
            scaleDetector.onTouchEvent(event)
            gestureDetector.onTouchEvent(event)
            true
        }

        setContentView(root)

        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        lifecycleScope.launch {
            val cached = LivePhotoUtils.cachedVideoUrl(picUrl, liveId)
            val videoUrl = cached ?: withContext(Dispatchers.IO) {
                networkRepo.getLivePhotoVideoUrl(LivePhotoUtils.resolverPicUrl(picUrl), liveId)
            }
            if (videoUrl.isNullOrEmpty()) {
                progress.visibility = View.GONE
                Toast.makeText(this@LivePhotoPlayerActivity, "未能解析实况视频地址", Toast.LENGTH_SHORT).show()
                finish()
                return@launch
            }
            LivePhotoUtils.cacheVideoUrl(picUrl, liveId, videoUrl)
            val localPath = withContext(Dispatchers.IO) { downloadToCache(videoUrl) }
            progress.visibility = View.GONE
            videoView?.setVideoPath(localPath ?: videoUrl)
        }
    }

    private fun resetZoom() {
        scale = 1f
        transX = 0f
        transY = 0f
        applyTransform()
    }

    private fun applyTransform() {
        val v = videoView ?: return
        if (scale <= 1f) {
            transX = 0f
            transY = 0f
        } else {
            val w = v.width.toFloat()
            val h = v.height.toFloat()
            if (w > 0 && h > 0) {
                transX = transX.coerceIn(w * (1 - scale), 0f)
                transY = transY.coerceIn(h * (1 - scale), 0f)
            }
        }
        v.scaleX = scale
        v.scaleY = scale
        v.translationX = transX
        v.translationY = transY
    }

    private fun downloadToCache(videoUrl: String): String? {
        return runCatching {
            val dir = File(cacheDir, "live_photo").apply { mkdirs() }
            val file = File(dir, videoUrl.hashCode().toString() + ".mp4")
            if (file.exists() && file.length() > 0) return file.absolutePath
            val temp = File(dir, file.name + ".tmp")
            URL(videoUrl).openStream().use { input ->
                temp.outputStream().use { output -> input.copyTo(output, 64 * 1024) }
            }
            if (temp.length() == 0L) {
                temp.delete()
                return null
            }
            temp.renameTo(file)
            dir.listFiles().orEmpty()
                .sortedByDescending { it.lastModified() }
                .drop(20)
                .forEach { it.delete() }
            file.absolutePath
        }.getOrNull()
    }

    override fun onPause() {
        videoView?.pause()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        videoView?.start()
    }

    override fun onDestroy() {
        videoView?.stopPlayback()
        videoView = null
        super.onDestroy()
    }
}
