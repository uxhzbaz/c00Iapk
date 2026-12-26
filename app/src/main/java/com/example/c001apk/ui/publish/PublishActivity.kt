package com.example.c001apk.ui.publish

import android.content.Context
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.MenuItem
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.ImageButton
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.ImageView
import android.widget.TextView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import androidx.lifecycle.lifecycleScope
import com.example.c001apk.databinding.ActivityCloudHistoryBinding
import com.example.c001apk.logic.network.ApiService
import com.example.c001apk.logic.network.ApiServiceCreator
import com.example.c001apk.logic.network.ServiceType
import com.example.c001apk.ui.base.BaseActivity
import com.example.c001apk.ui.discover.awaitCall
import com.example.c001apk.util.PrefManager
import com.example.c001apk.util.makeToast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.example.c001apk.logic.model.OSSUploadPrepareModel
import com.example.c001apk.util.ImageUtil.getImageDimensionsAndMD5
import com.example.c001apk.util.ossUpload
import com.google.gson.Gson
import java.util.UUID
import android.content.Intent
import android.widget.GridLayout
import com.example.c001apk.ui.feed.reply.attopic.AtTopicActivity
import com.example.c001apk.util.EmojiUtils
import com.example.c001apk.util.ImageUtil
import com.example.c001apk.util.SpannableStringBuilderUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class PublishActivity : BaseActivity<ActivityCloudHistoryBinding>() {

    private val api by lazy { ApiServiceCreator.create<ApiService>(ServiceType.API_SERVICE) }
    private val editId by lazy { intent.getStringExtra("editId").orEmpty() }
    private val types = listOf(
        "feed" to "普通动态",
        "article" to "图文文章",
        "vote" to "投票",
        "question" to "提问",
        "answer" to "回答",
        "forward" to "转发",
        "coolpic" to "酷图"
    )
    private lateinit var typeSpinner: Spinner
    private lateinit var titleInput: EditText
    private lateinit var messageInput: EditText
    private lateinit var picInput: EditText
    private lateinit var targetInput: EditText
    private lateinit var optionsInput: EditText
    private lateinit var statusText: TextView
    private lateinit var infoText: TextView
    private lateinit var imageRow: LinearLayout
    private lateinit var onlyMeCheck: CheckBox
    private val pickedUris = mutableListOf<android.net.Uri>()
    private val pickedTypes = mutableListOf<String>()
    private val pickedMd5 = mutableListOf<ByteArray?>()
    private val pickedModels = mutableListOf<OSSUploadPrepareModel>()
    private val atTopicLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            result.data?.getStringExtra("data")?.let { insertAtCursor(it) }
        }
    }
    private val pickImages = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> onImagesPicked(uris) }

    private fun onImagesPicked(uris: List<android.net.Uri>) {
        uris.forEach { pickedUri ->
            val uri = runCatching {
                val copied = java.io.File(
                    cacheDir,
                    "picked_${System.nanoTime()}.img"
                )
                contentResolver.openInputStream(pickedUri)?.use { input ->
                    copied.outputStream().use { output -> input.copyTo(output) }
                } ?: error("无法读取所选图片")
                if (copied.length() == 0L) error("所选图片为空")
                android.net.Uri.fromFile(copied)
            }.getOrElse { error ->
                makeToast("读取图片失败：${error.message}")
                return@forEach
            }
            val result = runCatching {
                getImageDimensionsAndMD5(contentResolver, uri)
            }.getOrNull() ?: (null to null)
            val rawType = result.first?.third?.takeIf { it.isNotEmpty() }
                ?: contentResolver.getType(uri).orEmpty()
            val type = when (rawType.lowercase()) {
                "image/png" -> "image/png"
                "image/webp" -> "image/webp"
                "image/gif" -> "image/gif"
                else -> "image/jpeg"
            }
            pickedUris.add(uri)
            pickedTypes.add(type)
            pickedMd5.add(result.second)
            pickedModels.add(
                OSSUploadPrepareModel(
                    name = UUID.randomUUID().toString().replace("-", "") + "." +
                        when (type) {
                            "image/png" -> "png"
                            "image/webp" -> "webp"
                            "image/gif" -> "gif"
                            else -> "jpg"
                        },
                    resolution = run {
                        var width = result.first?.first ?: 0
                        var height = result.first?.second ?: 0
                        if (width <= 0 || height <= 0) {
                            runCatching {
                                contentResolver.openInputStream(uri)?.use { stream ->
                                    android.graphics.BitmapFactory.decodeStream(stream)
                                }?.let { bitmap ->
                                    width = bitmap.width
                                    height = bitmap.height
                                    bitmap.recycle()
                                }
                            }
                        }
                        "${width.coerceAtLeast(1)}x${height.coerceAtLeast(1)}"
                    },
                    md5 = result.second?.joinToString("") { "%02x".format(it) } ?: ""
                )
            )
        }
        if (pickedUris.isNotEmpty()) {
            statusText.text = "已选择 ${pickedUris.size} 张图片，发布时自动上传"
            refreshEditor()
            picInput.visibility = android.view.View.GONE
        }
    }
    private var original = JSONObject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding.toolBar.title = if (editId.isEmpty()) "发布" else "编辑"
        setSupportActionBar(binding.toolBar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.swipeRefresh.isEnabled = false
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(32))
        }
        typeSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@PublishActivity,
                android.R.layout.simple_spinner_dropdown_item,
                types.map { it.second }
            )
            val initial = intent.getStringExtra("type").orEmpty()
            val index = types.indexOfFirst { it.first == initial }
            if (index >= 0) setSelection(index)
            isEnabled = editId.isEmpty()
        }
        titleInput = input("标题")
        messageInput = input("正文").apply {
            minLines = 6
            gravity = Gravity.TOP
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(8).toFloat()
                setStroke(dp(1), 0xFF5A6B62.toInt())
                setColor(0x00000000)
            }
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        picInput = input("封面图片链接（可空）")
        targetInput = input("粘贴要回答的问题或要转发的动态链接")
        optionsInput = input("投票选项，每行一个")
        statusText = TextView(this).apply {
            text = "草稿会自动保存"
            alpha = 0.65f
            setPadding(0, dp(8), 0, dp(8))
        }
        typeSpinner.visibility = android.view.View.GONE
        root.addView(typeSpinner)
        root.addView(titleInput)
        infoText = TextView(this).apply {
            alpha = 0.65f
            textSize = 13f
            setPadding(0, dp(4), 0, dp(4))
        }
        root.addView(infoText)
        root.addView(messageInput)
        imageRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, dp(8))
        }
        root.addView(android.widget.HorizontalScrollView(this).apply {
            addView(imageRow)
        })
        root.addView(picInput)
        root.addView(targetInput)
        root.addView(optionsInput)
        val countText = TextView(this).apply {
            text = "0/500"
            gravity = Gravity.END
            alpha = 0.6f
        }
        root.addView(countText)
        messageInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                countText.text = "${s?.length ?: 0}/500"
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })
        onlyMeCheck = CheckBox(this).apply { text = "仅自己可见" }
        root.addView(onlyMeCheck)
        val iconBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, dp(8))
        }
        listOf(
            com.example.c001apk.R.drawable.ic_emoji to { showEmojiPanel() },
            com.example.c001apk.R.drawable.ic_image to {
                pickImages.launch(arrayOf("image/*"))
            },
            com.example.c001apk.R.drawable.ic_at to {
                atTopicLauncher.launch(
                    Intent(this, AtTopicActivity::class.java).putExtra("type", "user")
                )
            },
            com.example.c001apk.R.drawable.ic_keyboard to {
                val imm = getSystemService(android.content.Context.INPUT_METHOD_SERVICE)
                    as android.view.inputmethod.InputMethodManager
                imm.hideSoftInputFromWindow(messageInput.windowToken, 0)
            }
        ).forEach { (icon, action) ->
            iconBar.addView(ImageButton(this).apply {
                setImageResource(icon)
                setColorFilter(0xFF333333.toInt())
                background = null
                setPadding(dp(16), dp(10), dp(16), dp(10))
                setOnClickListener { action() }
            }, LinearLayout.LayoutParams(0, -2, 1f))
        }
        iconBar.addView(TextView(this).apply {
            text = "#"
            textSize = 24f
            gravity = Gravity.CENTER
            setOnClickListener {
                atTopicLauncher.launch(
                    Intent(this@PublishActivity, AtTopicActivity::class.java)
                        .putExtra("type", "topic")
                )
            }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(iconBar)
        root.addView(statusText)
        fun refreshFields() {
            val type = types[typeSpinner.selectedItemPosition].first
            titleInput.visibility =
                if (type in listOf("article", "vote", "question")) android.view.View.VISIBLE else android.view.View.GONE
            picInput.visibility =
                if (type in listOf("article", "coolpic")) android.view.View.VISIBLE else android.view.View.GONE
            targetInput.visibility =
                if (type in listOf("answer", "forward")) android.view.View.VISIBLE else android.view.View.GONE
            optionsInput.visibility =
                if (type == "vote") android.view.View.VISIBLE else android.view.View.GONE
            binding.toolBar.title = if (editId.isNotEmpty()) "编辑" else when (type) {
                "article" -> "发布图文"
                "vote" -> "发布投票"
                "question" -> "发布提问"
                "coolpic" -> "发布酷图"
                "answer" -> "回答问题"
                "forward" -> "转发动态"
                else -> "发布动态"
            }
            messageInput.hint = when (type) {
                "article" -> "正文"
                "question" -> "补充说明（可空）"
                "vote" -> "投票说明（可空）"
                "coolpic" -> "给图片配一句话"
                "answer" -> "写下你的回答"
                "forward" -> "转发理由（可空）"
                else -> "分享你的想法"
            }
        }
        typeSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: android.widget.AdapterView<*>?,
                view: android.view.View?,
                position: Int,
                id: Long
            ) {
                refreshFields()
                restoreDraft()
            }

            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
        }
        refreshFields()
        root.addView(Button(this).apply {
            text = if (editId.isEmpty()) "发布" else "保存修改"
            setOnClickListener { submit() }
        })
        root.addView(Button(this).apply {
            text = "清除草稿"
            setOnClickListener {
                clearDraft()
                titleInput.text.clear()
                messageInput.text.clear()
                picInput.text.clear()
                targetInput.text.clear()
                optionsInput.text.clear()
            }
        })
        binding.swipeRefresh.removeAllViews()
        binding.swipeRefresh.addView(
            ScrollView(this).apply { addView(root) },
            android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        restoreDraft()
        listOf(titleInput, messageInput, picInput, targetInput, optionsInput).forEach {
            it.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    saveDraft()
                    refreshEditor()
                }
            })
        }
        refreshEditor()
        if (editId.isNotEmpty()) loadOriginal()
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) finish()
        return true
    }

    private fun uploadPickedThenSubmit() {
        statusText.text = "正在上传图片"
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching {
                val data = hashMapOf(
                    "uploadBucket" to "image",
                    "uploadDir" to "feed",
                    "is_anonymous" to "0",
                    "uploadFileList" to Gson().toJson(pickedModels),
                    "toUid" to ""
                )
                val response = api.postOSSUploadPrepare(data).awaitCall()
                val info = response.data ?: error("上传准备失败")
                val urls = info.fileInfo.joinToString(",") {
                    info.uploadPrepareInfo.uploadImagePrefix + "/" + it.uploadFileName
                }
                ossUpload(
                    this@PublishActivity, info, pickedUris, pickedTypes, pickedMd5,
                    iOnSuccess = { index ->
                        if (index == pickedUris.lastIndex) {
                            runOnUiThread {
                                val existing = picInput.text.toString().trim()
                                picInput.setText(
                                    if (existing.isEmpty()) urls else "$existing,$urls"
                                )
                                pickedUris.clear()
                                submit()
                            }
                        }
                    },
                    iOnFailure = {
                        runOnUiThread { makeToast("图片上传失败，请重试") }
                    },
                    closeDialog = {}
                )
            }.onFailure { error ->
                withContext(Dispatchers.Main) {
                    makeToast("图片上传失败：${error.message ?: "未知错误"}")
                }
            }
        }
    }

    private fun showEmojiPanel() {
        val grid = GridLayout(this).apply {
            columnCount = 6
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle("选择表情")
            .setView(ScrollView(this).apply { addView(grid) })
            .create()
        EmojiUtils.emojiMap.entries.drop(4).forEach { (name, res) ->
            grid.addView(ImageView(this).apply {
                setImageResource(res)
                layoutParams = GridLayout.LayoutParams().apply {
                    width = dp(48)
                    height = dp(48)
                    setMargins(dp(4), dp(4), dp(4), dp(4))
                }
                setOnClickListener {
                    insertAtCursor(name)
                    dialog.dismiss()
                }
            })
        }
        dialog.show()
    }

    private fun insertAtCursor(text: String) {
        val start = messageInput.selectionStart.coerceAtLeast(0)
        messageInput.text.insert(start, text)
        messageInput.setSelection(start + text.length)
        renderEmojiInEditor()
        messageInput.requestFocus()
    }

    private fun input(hintText: String) = EditText(this).apply {
        hint = hintText
        setPadding(dp(4), dp(12), dp(4), dp(12))
    }

    private fun draftKey(): String {
        val type = types[typeSpinner.selectedItemPosition].first
        return "draft_${PrefManager.uid}_${if (editId.isEmpty()) type else "edit_$editId"}"
    }

    private fun saveDraft() {
        val data = JSONObject()
            .put("title", titleInput.text.toString())
            .put("message", messageInput.text.toString())
            .put("pic", picInput.text.toString())
            .put("target", targetInput.text.toString())
            .put("options", optionsInput.text.toString())
            .put("time", System.currentTimeMillis())
        getSharedPreferences("publish_drafts", Context.MODE_PRIVATE)
            .edit().putString(draftKey(), data.toString()).apply()
        statusText.text = "草稿已自动保存"
    }

    private fun restoreDraft() {
        val text = getSharedPreferences("publish_drafts", Context.MODE_PRIVATE)
            .getString(draftKey(), "").orEmpty()
        if (text.isEmpty()) return
        val data = runCatching { JSONObject(text) }.getOrNull() ?: return
        titleInput.setText(data.optString("title"))
        messageInput.setText(data.optString("message"))
        picInput.setText(data.optString("pic"))
        targetInput.setText(data.optString("target"))
        optionsInput.setText(data.optString("options"))
        statusText.text = "已恢复草稿"
    }

    private fun clearDraft() {
        getSharedPreferences("publish_drafts", Context.MODE_PRIVATE)
            .edit().remove(draftKey()).apply()
        statusText.text = "草稿已清除"
    }

    private fun refreshEditor() {
        if (!::imageRow.isInitialized) return
        val picUrls = picInput.text.toString().split(",")
            .map { it.trim() }.filter { it.isNotEmpty() }
        val info = mutableListOf<String>()
        if (editId.isNotEmpty()) {
            val dateline = original.optLong("dateline")
            if (dateline > 0) {
                info.add(
                    java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.CHINA)
                        .format(java.util.Date(dateline * 1000))
                )
            }
            original.optString("feedType").ifEmpty { original.optString("type") }
                .takeIf { it.isNotEmpty() }?.let { info.add(it) }
            if (original.optString("status") == "-1") info.add("仅自己可见")
        }
        info.add("图片 ${picUrls.size + pickedUris.size} 张")
        infoText.text = info.joinToString(" · ")
        imageRow.removeAllViews()
        picUrls.forEachIndexed { index, url ->
            val cell = android.widget.FrameLayout(this)
            cell.addView(ImageView(this).apply {
                layoutParams = android.widget.FrameLayout.LayoutParams(dp(96), dp(96))
                scaleType = ImageView.ScaleType.CENTER_CROP
                ImageUtil.showIMG(this, url)
            })
            cell.addView(TextView(this).apply {
                text = "×"
                textSize = 18f
                gravity = Gravity.CENTER
                setPadding(dp(6), 0, dp(6), 0)
                layoutParams = android.widget.FrameLayout.LayoutParams(
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP or Gravity.END
                )
                setOnClickListener {
                    val urls = picInput.text.toString().split(",")
                        .map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
                    if (index in urls.indices) urls.removeAt(index)
                    picInput.setText(urls.joinToString(","))
                }
            })
            cell.layoutParams = LinearLayout.LayoutParams(dp(96), dp(96)).apply {
                setMargins(0, 0, dp(8), 0)
            }
            imageRow.addView(cell)
        }
        pickedUris.forEachIndexed { index, uri ->
            val cell = android.widget.FrameLayout(this)
            cell.addView(ImageView(this).apply {
                layoutParams = android.widget.FrameLayout.LayoutParams(dp(96), dp(96))
                scaleType = ImageView.ScaleType.CENTER_CROP
                setImageURI(uri)
            })
            cell.addView(TextView(this).apply {
                text = "×"
                textSize = 18f
                gravity = Gravity.CENTER
                setPadding(dp(6), 0, dp(6), 0)
                layoutParams = android.widget.FrameLayout.LayoutParams(
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP or Gravity.END
                )
                setOnClickListener {
                    if (index in pickedUris.indices) {
                        pickedUris.removeAt(index)
                        if (index in pickedTypes.indices) pickedTypes.removeAt(index)
                        if (index in pickedMd5.indices) pickedMd5.removeAt(index)
                        if (index in pickedModels.indices) pickedModels.removeAt(index)
                    }
                    refreshEditor()
                }
            })
            cell.layoutParams = LinearLayout.LayoutParams(dp(96), dp(96)).apply {
                setMargins(0, 0, dp(8), 0)
            }
            imageRow.addView(cell)
        }
    }

    private fun renderEmojiInEditor() {
        val text = messageInput.text.toString()
        if (!text.contains("[")) return
        val selection = messageInput.selectionStart.coerceIn(0, text.length)
        messageInput.setText(
            SpannableStringBuilderUtil.setText(this, text, dp(16).toFloat(), null)
        )
        messageInput.setSelection(selection.coerceAtMost(messageInput.text.length))
    }

    private fun loadOriginal() {
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    JSONObject(api.getFeedChangeDetail(editId).awaitCall().string())
                        .optJSONObject("data") ?: JSONObject()
                }
            }.onSuccess { data ->
                original = data
                if (messageInput.text.isEmpty()) {
                    messageInput.setText(
                        data.optString("message_raw_input").ifEmpty { data.optString("message") }
                    )
                }
                if (titleInput.text.isEmpty()) {
                    titleInput.setText(
                        data.optString("message_title").ifEmpty { data.optString("messageTitle") }
                    )
                }
                if (picInput.text.isEmpty()) {
                    val arr = data.optJSONArray("picArr") ?: data.optJSONArray("pics")
                    val pics = if (arr != null && arr.length() > 0) {
                        (0 until arr.length()).map { arr.optString(it) }
                            .filter { it.isNotEmpty() }.joinToString(",")
                    } else data.optString("pic")
                    picInput.setText(pics)
                }
                renderEmojiInEditor()
                refreshEditor()
            }.onFailure { makeToast(it.message ?: "读取原动态失败") }
        }
    }

    private fun baseForm(): HashMap<String, String> {
        val form = HashMap<String, String>()
        val keys = listOf(
            "id", "message", "type", "pic", "status", "publish_status", "location",
            "long_location", "latitude", "longitude", "media_url", "media_type",
            "media_pic", "message_title", "message_brief", "extra_title", "extra_url",
            "extra_key", "extra_pic", "extra_info", "message_cover", "original_type",
            "is_editInDyh", "forwardid", "fid", "dyhId", "targetType", "productId",
            "targetId", "location_city", "location_country", "disallow_reply",
            "vote_score", "replyWithForward", "media_info", "insert_product_media",
            "is_ks_doc", "goods_list_id", "is_html_article"
        )
        keys.forEach { form[it] = "" }
        form["status"] = if (::onlyMeCheck.isInitialized && onlyMeCheck.isChecked) "-1" else "1"
        form["publish_status"] = "0"
        form["latitude"] = "0.0"
        form["longitude"] = "0.0"
        form["media_type"] = "0"
        form["original_type"] = "0"
        form["is_editInDyh"] = "0"
        form["disallow_reply"] = "0"
        form["vote_score"] = "0"
        form["replyWithForward"] = "0"
        form["insert_product_media"] = "0"
        form["is_ks_doc"] = "0"
        form["is_html_article"] = "0"
        return form
    }

    private fun submit() {
        if (pickedUris.isNotEmpty()) {
            uploadPickedThenSubmit()
            return
        }
        if (!PrefManager.isLogin) {
            makeToast("请先登录")
            return
        }
        val type = types[typeSpinner.selectedItemPosition].first
        val title = titleInput.text.toString().trim()
        val message = messageInput.text.toString().trim()
        if (message.isEmpty()) {
            makeToast("正文不能为空")
            return
        }
        val form = baseForm()
        if (editId.isNotEmpty()) {
            val keys = original.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = original.opt(key)
                if (value is String || value is Number || value is Boolean) {
                    form[key] = value.toString()
                }
            }
            form["id"] = editId
        }
        form["message"] = message
        form["pic"] = picInput.text.toString().trim()
        form["message_title"] = title
        when (type) {
            "article" -> {
                if (title.isEmpty()) {
                    makeToast("图文标题不能为空")
                    return
                }
                form["type"] = "feed"
                form["is_html_article"] = "1"
                form["message"] = JSONArray()
                    .put(JSONObject().put("type", "text").put("message", message))
                    .toString()
                form["pic"] = ""
                form["message_cover"] = picInput.text.toString().substringBefore(",").trim()
                form["message_brief"] = message.take(120)
            }
            "vote" -> {
                val lines = optionsInput.text.toString().lines().map { it.trim() }
                    .filter { it.isNotEmpty() }
                val durationLine = lines.lastOrNull()?.takeIf { it.startsWith("#") }
                val options = if (durationLine == null) lines else lines.dropLast(1)
                if (title.isEmpty() || options.size < 2) {
                    makeToast("投票需要标题和至少两个选项")
                    return
                }
                form["type"] = "vote"
                options.take(10).forEachIndexed { index, option ->
                    form["vote_option[$index]"] = option
                }
                form["vote_type"] = "0"
                form["vote_min_select_num"] = "1"
                form["vote_max_select_num"] = "1"
                form["vote_end_time"] = when (durationLine?.removePrefix("#")?.toIntOrNull()) {
                    1 -> "86400"
                    30 -> "2592000"
                    else -> "604800"
                }
                form["vote_show_author"] = "1"
                form["vote_tag"] = ""
                form["vote_page"] = ""
            }
            "question" -> {
                if (title.isEmpty()) {
                    makeToast("问题标题不能为空")
                    return
                }
                form["type"] = "question"
            }
            "answer" -> {
                form["type"] = "answer"
                form["fid"] = targetInput.text.toString().trim()
            }
            "forward" -> {
                form["type"] = "feed"
                form["forwardid"] = targetInput.text.toString().trim()
            }
            "coolpic" -> {
                if (picInput.text.toString().trim().isEmpty()) {
                    makeToast("酷图需要填写图片链接")
                    return
                }
                form["type"] = "feed"
                form["feedType"] = "picture"
            }
            else -> {
                form["type"] = "feed"
                val target = targetInput.text.toString().trim().let { Regex("\\d+").findAll(it).lastOrNull()?.value ?: it }
                if (target.isNotEmpty()) {
                    form["targetType"] = "product_phone"
                    form["targetId"] = target
                    form["productId"] = target
                }
            }
        }
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    if (editId.isEmpty()) api.postCreateFeedRaw(form).awaitCall().string()
                    else api.postChangeFeed(form).awaitCall().string()
                }
            }.onSuccess { text ->
                val root = JSONObject(text)
                val messageText = root.optString("message")
                if (root.optString("messageStatus") == "err_request_captcha") {
                    showCaptcha(form)
                } else if (messageText.isNotEmpty() && root.optJSONObject("data") == null) {
                    makeToast(messageText)
                } else {
                    clearDraft()
                    makeToast(if (editId.isEmpty()) "发布成功" else "修改已保存")
                    finish()
                }
            }.onFailure { makeToast(it.message ?: "发布失败") }
        }
    }

    private fun showCaptcha(form: HashMap<String, String>) {
        lifecycleScope.launch {
            val bitmap = runCatching {
                withContext(Dispatchers.IO) {
                    val body = api.getValidateCaptcha(
                        "/v6/account/captchaImage?${System.currentTimeMillis() / 1000}&w=270&h=113"
                    ).awaitCall()
                    android.graphics.BitmapFactory.decodeStream(body.byteStream())
                }
            }.getOrNull()
            val image = ImageView(this@PublishActivity).apply {
                setImageBitmap(bitmap)
                layoutParams = LinearLayout.LayoutParams(dp(270), dp(113))
            }
            val codeInput = EditText(this@PublishActivity).apply {
                hint = "图形验证码"
                setSingleLine()
            }
            val root = LinearLayout(this@PublishActivity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(20), dp(8), dp(20), 0)
                addView(image)
                addView(codeInput)
            }
            MaterialAlertDialogBuilder(this@PublishActivity)
                .setTitle("请输入图形验证码")
                .setView(root)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("验证并发布") { _, _ ->
                    lifecycleScope.launch {
                        val ok = runCatching {
                            withContext(Dispatchers.IO) {
                                val validate = HashMap<String, String?>()
                                validate["type"] = "err_request_captcha"
                                validate["code"] = codeInput.text.toString().trim()
                                validate["mobile"] = ""
                                validate["idcard"] = ""
                                validate["name"] = ""
                                api.postRequestValidate(validate).awaitCall().data.orEmpty()
                            }
                        }.getOrDefault("")
                        if (ok == "验证通过") {
                            val text = runCatching {
                                withContext(Dispatchers.IO) {
                                    if (editId.isEmpty()) api.postCreateFeedRaw(form).awaitCall().string()
                                    else api.postChangeFeed(form).awaitCall().string()
                                }
                            }.getOrDefault("")
                            val rootJson = runCatching { JSONObject(text) }.getOrNull()
                            if (rootJson?.optJSONObject("data") != null) {
                                clearDraft()
                                makeToast("发布成功")
                                finish()
                            } else {
                                makeToast(rootJson?.optString("message") ?: "发布失败")
                            }
                        } else {
                            makeToast("验证码不正确")
                        }
                    }
                }
                .show()
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
