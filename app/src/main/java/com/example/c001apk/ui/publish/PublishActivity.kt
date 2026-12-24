package com.example.c001apk.ui.publish

import android.content.Context
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.MenuItem
import android.view.View
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageButton
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class PublishActivity : BaseActivity<ActivityCloudHistoryBinding>() {

    private val api by lazy { ApiServiceCreator.create<ApiService>(ServiceType.API_SERVICE) }
    private val editId by lazy { intent.getStringExtra("editId").orEmpty() }
    private val types = listOf(
        "feed" to "动态",
        "article" to "图文",
        "question" to "提问",
        "vote" to "投票",
        "coolpic" to "酷图",
        "answer" to "回答",
        "forward" to "转发"
    )
    private var selectedType = "feed"
    private var visibleOnlyMe = false
    private lateinit var titleInput: EditText
    private lateinit var messageInput: EditText
    private lateinit var picInput: EditText
    private lateinit var targetInput: EditText
    private lateinit var optionsInput: EditText
    private lateinit var statusText: TextView
    private var original = JSONObject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding.toolBar.visibility = View.GONE
        binding.swipeRefresh.isEnabled = false
        selectedType = intent.getStringExtra("type").orEmpty()
            .takeIf { value -> types.any { it.first == value } } ?: "feed"

        titleInput = input("标题").apply { textSize = 20f; setTypeface(typeface, Typeface.BOLD) }
        messageInput = input("分享这一刻的酷搞感受，与酷友讨论数码生活…").apply {
            minLines = 10
            gravity = Gravity.TOP
            textSize = 17f
        }
        picInput = input("图片链接，逗号分隔")
        targetInput = input("目标 ID（回答 / 转发 / 产品，可空）")
        optionsInput = input("投票选项，每行一个\n最后一行写 #1 / #7 / #30 表示天数").apply {
            minLines = 4
            gravity = Gravity.TOP
        }
        statusText = TextView(this).apply {
            text = "草稿会自动保存"
            alpha = 0.55f
            textSize = 12f
        }

        val page = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(10), dp(12), dp(10))
        }
        topBar.addView(TextView(this).apply {
            text = "✕"
            textSize = 22f
            setPadding(dp(12), dp(6), dp(12), dp(6))
            setOnClickListener { finish() }
        })
        val tabRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = pill(0xFFF0F2F0.toInt())
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        val tabViews = mutableListOf<TextView>()
        fun refreshTabs() {
            tabViews.forEachIndexed { index, view ->
                val selected = types[index].first == selectedType
                view.background = if (selected) pill(0xFFFFFFFF.toInt()) else null
                view.setTextColor(if (selected) 0xFF0B8A4B.toInt() else 0xFF666666.toInt())
                view.setTypeface(view.typeface, if (selected) Typeface.BOLD else Typeface.NORMAL)
            }
            titleInput.visibility =
                if (selectedType in listOf("article", "vote", "question")) View.VISIBLE else View.GONE
            (optionsInput.parent as? View)?.visibility =
                if (selectedType == "vote") View.VISIBLE else View.GONE
            (targetInput.parent as? View)?.visibility =
                if (selectedType in listOf("answer", "forward")) View.VISIBLE else View.GONE
            (picInput.parent as? View)?.visibility =
                if (selectedType in listOf("coolpic", "article")) View.VISIBLE else View.GONE
            messageInput.hint = when (selectedType) {
                "article" -> "写下你的图文内容…"
                "question" -> "补充问题背景，方便酷友回答…"
                "vote" -> "投票说明…"
                "coolpic" -> "给这张酷图配一句话…"
                else -> "分享这一刻的酷搞感受，与酷友讨论数码生活…"
            }
        }
        types.take(5).forEach { (value, label) ->
            val tab = TextView(this).apply {
                text = label
                textSize = 15f
                setPadding(dp(14), dp(7), dp(14), dp(7))
                isEnabled = editId.isEmpty()
                setOnClickListener {
                    selectedType = value
                    refreshTabs()
                    restoreDraft()
                }
            }
            tabViews.add(tab)
            tabRow.addView(tab)
        }
        topBar.addView(HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(tabRow)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        topBar.addView(TextView(this).apply {
            text = "预览"
            textSize = 16f
            setTextColor(0xFF0B8A4B.toInt())
            setPadding(dp(10), dp(8), dp(6), dp(8))
            setOnClickListener { showPreview() }
        })
        topBar.addView(TextView(this).apply {
            text = if (editId.isEmpty()) "发布" else "保存"
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(dp(10), dp(8), dp(6), dp(8))
            setOnClickListener { submit() }
        })
        page.addView(topBar)
        page.addView(divider())

        val publishRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(14), dp(16), dp(14))
        }
        publishRow.addView(TextView(this).apply {
            text = "＋  发布到"
            textSize = 17f
            setTypeface(typeface, Typeface.BOLD)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        val visibility = TextView(this).apply {
            text = "🌐 所有人可见 ⌄"
            textSize = 14f
            background = pill(0xFFF0F2F0.toInt())
            setPadding(dp(14), dp(8), dp(14), dp(8))
            setOnClickListener {
                visibleOnlyMe = !visibleOnlyMe
                text = if (visibleOnlyMe) "🔒 仅自己可见 ⌄" else "🌐 所有人可见 ⌄"
            }
        }
        publishRow.addView(visibility)
        page.addView(publishRow)
        page.addView(divider())

        val editor = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(24))
        }
        editor.addView(titleInput)
        editor.addView(messageInput)
        editor.addView(card(optionsInput))
        editor.addView(card(picInput))
        editor.addView(card(targetInput))
        editor.addView(statusText)
        page.addView(ScrollView(this).apply { addView(editor) },
            LinearLayout.LayoutParams(-1, 0, 1f))

        val chips = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        listOf("薅羊毛小分队", "酷安夜话", "Magisk模块", "壁纸", "数码日常").forEach { topic ->
            chips.addView(TextView(this).apply {
                text = "# $topic"
                textSize = 14f
                background = pill(0xFFF0F2F0.toInt())
                setPadding(dp(14), dp(8), dp(14), dp(8))
                layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
                    marginEnd = dp(8)
                }
                setOnClickListener { insertText("#$topic# ") }
            })
        }
        page.addView(HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(chips)
        })
        page.addView(divider())

        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(10))
        }
        listOf(
            "☺" to { insertText("😀") },
            "🖼" to { (picInput.parent as? View)?.visibility = View.VISIBLE; picInput.requestFocus() },
            "@" to { insertText("@") },
            "#" to { insertText("#") },
            "⊞" to { showMoreTypes() },
            "🛍" to { insertText("#好物# ") },
            "⚙" to { showDraftMenu() }
        ).forEach { (label, action) ->
            toolbar.addView(TextView(this).apply {
                text = label
                textSize = 22f
                gravity = Gravity.CENTER
                setPadding(dp(10), dp(8), dp(10), dp(8))
                setOnClickListener { action() }
            }, LinearLayout.LayoutParams(0, -2, 1f))
        }
        page.addView(toolbar)

        binding.swipeRefresh.removeAllViews()
        binding.swipeRefresh.addView(
            page,
            android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        refreshTabs()
        restoreDraft()
        listOf(titleInput, messageInput, picInput, targetInput, optionsInput).forEach {
            it.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) = saveDraft()
            })
        }
        if (editId.isNotEmpty()) loadOriginal()
    }

    private fun pill(color: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(999).toFloat()
            setColor(color)
        }
    }

    private fun divider(): View {
        return View(this).apply {
            setBackgroundColor(0xFFE8EAE8.toInt())
            layoutParams = LinearLayout.LayoutParams(-1, dp(1))
        }
    }

    private fun card(view: View): FrameLayout {
        return FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(24).toFloat()
                setColor(0xFFF5F7F5.toInt())
            }
            setPadding(dp(16), dp(6), dp(16), dp(6))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(10)
                bottomMargin = dp(6)
            }
            addView(view)
        }
    }

    private fun insertText(text: String) {
        val start = messageInput.selectionStart.coerceAtLeast(0)
        messageInput.text.insert(start, text)
        messageInput.requestFocus()
    }

    private fun showPreview() {
        val title = titleInput.text.toString().trim()
        val message = messageInput.text.toString().trim()
        MaterialAlertDialogBuilder(this)
            .setTitle(title.ifEmpty { types.first { it.first == selectedType }.second })
            .setMessage(message.ifEmpty { "还没有内容" })
            .setPositiveButton("继续编辑", null)
            .show()
    }

    private fun showMoreTypes() {
        val labels = arrayOf("回答", "转发")
        MaterialAlertDialogBuilder(this)
            .setTitle("更多类型")
            .setItems(labels) { _, which ->
                selectedType = listOf("answer", "forward")[which]
                (targetInput.parent as? View)?.visibility = View.VISIBLE
                restoreDraft()
            }
            .show()
    }

    private fun showDraftMenu() {
        MaterialAlertDialogBuilder(this)
            .setTitle("草稿")
            .setItems(arrayOf("清除草稿")) { _, _ ->
                clearDraft()
                titleInput.text.clear()
                messageInput.text.clear()
                picInput.text.clear()
                targetInput.text.clear()
                optionsInput.text.clear()
            }
            .show()
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) finish()
        return true
    }

    private fun input(hintText: String) = EditText(this).apply {
        hint = hintText
        background = null
        setPadding(dp(2), dp(14), dp(2), dp(14))
    }

    private fun draftKey(): String {
        val type = selectedType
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
                if (picInput.text.isEmpty()) picInput.setText(data.optString("pic"))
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
        form["status"] = if (visibleOnlyMe) "-1" else "1"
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
        if (!PrefManager.isLogin) {
            makeToast("请先登录")
            return
        }
        val type = selectedType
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
                val target = targetInput.text.toString().trim()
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
