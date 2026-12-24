package com.example.c001apk.ui.account

import android.app.DownloadManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.c001apk.R
import com.example.c001apk.databinding.ActivityCloudHistoryBinding
import com.example.c001apk.logic.network.ApiService
import com.example.c001apk.logic.network.ApiServiceCreator
import com.example.c001apk.logic.network.ServiceType
import com.example.c001apk.ui.base.BaseActivity
import com.example.c001apk.ui.discover.awaitCall
import com.example.c001apk.ui.others.WebViewActivity
import com.example.c001apk.util.AccountManager
import com.example.c001apk.util.IntentUtil
import com.example.c001apk.util.PrefManager
import com.example.c001apk.util.makeToast
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLDecoder

class AccountCenterActivity : BaseActivity<ActivityCloudHistoryBinding>() {

    private data class Row(val id: String, val title: String, val sub: String, val action: () -> Unit)

    private val api by lazy { ApiServiceCreator.create<ApiService>(ServiceType.API_SERVICE) }
    private var rows = emptyList<Row>()
    private var tab = "account"
    private val tabs = listOf(
        "account" to "账号",
        "notifications" to "通知",
        "downloads" to "下载",
        "settings" to "设置",
        "diagnostics" to "诊断"
    )

    private val adapter = object : RecyclerView.Adapter<Holder>() {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val root = LinearLayout(parent.context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(20), dp(16), dp(20), dp(16))
                layoutParams = RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
            val title = TextView(parent.context).apply { textSize = 17f; maxLines = 2 }
            val sub = TextView(parent.context).apply {
                textSize = 13f
                alpha = 0.65f
                maxLines = 4
                setPadding(0, dp(4), 0, 0)
            }
            root.addView(title)
            root.addView(sub)
            return Holder(root, title, sub)
        }

        override fun getItemCount() = rows.size

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val row = rows[position]
            holder.title.text = row.title
            holder.sub.text = row.sub
            holder.sub.isVisible = row.sub.isNotEmpty()
            holder.itemView.setOnClickListener { row.action() }
        }
    }

    private class Holder(view: View, val title: TextView, val sub: TextView) :
        RecyclerView.ViewHolder(view)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tab = intent.getStringExtra("tab") ?: "account"
        setSupportActionBar(binding.toolBar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.indicator.root.isVisible = false
        binding.recyclerView.layoutManager = LinearLayoutManager(this)
        binding.recyclerView.adapter = adapter
        binding.swipeRefresh.setOnRefreshListener { refresh() }
        refresh()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        tabs.forEachIndexed { index, item -> menu.add(0, index + 1, index, item.second) }
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when {
            item.itemId == android.R.id.home -> finish()
            item.itemId in 1..tabs.size -> {
                tab = tabs[item.itemId - 1].first
                refresh()
            }
        }
        return true
    }

    private fun refresh() {
        val titleText = tabs.firstOrNull { it.first == tab }?.second ?: "账号与设置"
        binding.toolBar.title = titleText
        supportActionBar?.title = titleText
        binding.swipeRefresh.isRefreshing = true
        when (tab) {
            "account" -> showAccount()
            "notifications" -> loadNotifications()
            "downloads" -> showDownloads()
            "settings" -> showSettings()
            else -> showDiagnostics()
        }
        binding.swipeRefresh.isRefreshing = false
    }

    private fun setRows(value: List<Row>) {
        rows = value
        adapter.notifyDataSetChanged()
    }

    private fun showAccount() {
        val accountRows = AccountManager.accounts.map { account ->
            Row(account.uid, decodeName(account.username).ifEmpty { account.uid }, "切换到此账号") {
                AccountManager.switchTo(account)
                makeToast("已切换账号")
                refresh()
            }
        }
        setRows(
            listOf(
                Row(
                    "current",
                    if (PrefManager.isLogin) decodeName(PrefManager.username) else "未登录",
                    if (PrefManager.isLogin) "UID ${PrefManager.uid}" else "使用 Cookie 或官方授权登录"
                ) {},
                Row("cookie", "Cookie 导入登录", "粘贴包含 uid、username、token 的 Cookie") {
                    importCookie()
                },
                Row("official", "官方授权登录", "打开酷安官方登录页") {
                    IntentUtil.startActivity<WebViewActivity>(this) {
                        putExtra("url", "https://account.coolapk.com/auth/login?type=mobile")
                    }
                },
                Row("profile", "资料与账号绑定", "读取并更新账号系统配置") { accountConfig() },
                Row("privacy", "隐私与通知设置", "读取 system_config 并逐项切换") { accountConfig() }
            ) + accountRows
        )
    }

    private fun importCookie() {
        val input = EditText(this).apply {
            hint = "uid=...; username=...; token=..."
            minLines = 4
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("Cookie 导入")
            .setView(input)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton("导入") { _, _ ->
                val values = input.text.toString().split(";")
                    .mapNotNull {
                        val parts = it.trim().split("=", limit = 2)
                        if (parts.size == 2) parts[0].trim() to parts[1].trim() else null
                    }.toMap()
                val uid = values["uid"].orEmpty()
                val token = values["token"].orEmpty()
                if (uid.isEmpty() || token.isEmpty()) {
                    makeToast("Cookie 缺少 uid 或 token")
                    return@setPositiveButton
                }
                PrefManager.uid = uid
                PrefManager.username = decodeName(values["username"].orEmpty())
                PrefManager.token = token
                PrefManager.isLogin = true
                AccountManager.saveCurrent()
                lifecycleScope.launch {
                    val ok = runCatching {
                        withContext(Dispatchers.IO) {
                            api.checkLoginInfo(1).awaitCall().string()
                        }
                    }.isSuccess
                    makeToast(if (ok) "Cookie 登录成功" else "Cookie 已保存，校验未通过")
                    refresh()
                }
            }
            .show()
    }

    private fun accountConfig() {
        if (!PrefManager.isLogin) {
            makeToast("请先登录")
            return
        }
        lifecycleScope.launch {
            val config = runCatching {
                withContext(Dispatchers.IO) {
                    val root = JSONObject(
                        api.loadAccountConfig("system_config").awaitCall().string()
                    )
                    val data = root.opt("data")
                    when (data) {
                        is JSONObject -> data
                        is String -> runCatching { JSONObject(data) }.getOrDefault(JSONObject())
                        else -> JSONObject()
                    }
                }
            }.getOrDefault(JSONObject())
            val keys = buildList {
                val iterator = config.keys()
                while (iterator.hasNext()) add(iterator.next())
            }.sorted()
            if (keys.isEmpty()) {
                MaterialAlertDialogBuilder(this@AccountCenterActivity)
                    .setTitle("账号配置")
                    .setMessage("服务端未返回可编辑的 system_config")
                    .setPositiveButton(android.R.string.ok, null)
                    .show()
                return@launch
            }
            MaterialAlertDialogBuilder(this@AccountCenterActivity)
                .setTitle("隐私与通知设置")
                .setItems(keys.map { "$it = ${config.opt(it)}" }.toTypedArray()) { _, which ->
                    val key = keys[which]
                    val current = config.opt(key)
                    val next = when (current) {
                        is Boolean -> !current
                        is Number -> if (current.toInt() == 0) 1 else 0
                        else -> if (current.toString() == "0") "1" else "0"
                    }
                    val patch = JSONObject().put(key, next)
                    lifecycleScope.launch {
                        runCatching {
                            withContext(Dispatchers.IO) {
                                api.updateAccountConfig("system_config", patch.toString())
                                    .awaitCall().string()
                            }
                        }.onSuccess { makeToast("已更新 $key") }
                            .onFailure { makeToast(it.message ?: "更新失败") }
                    }
                }
                .show()
        }
    }

    private fun loadNotifications() {
        if (!PrefManager.isLogin) {
            setRows(listOf(Row("", "未登录", "登录后读取通知") {}))
            return
        }
        lifecycleScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    parseNotifications(api.getNotificationList(1).awaitCall().string())
                }
            }
            val list = result.getOrDefault(emptyList())
            setRows(
                listOf(
                    Row("read", "全部标为已读", "清除通知计数") { clearNotifications() },
                    Row("delete", "删除全部通知", "notificationV18/deleteAll") { deleteNotifications() },
                    Row("system", "发送系统通知测试", "验证通知渠道") {
                        postSystemNotification("酷安通知", "系统通知渠道可用")
                    }
                ) + list
            )
            if (list.isNotEmpty()) {
                postSystemNotification("酷安新通知", list.first().title)
            }
        }
    }

    private fun parseNotifications(text: String): List<Row> {
        val root = JSONObject(text)
        val data = root.optJSONArray("data") ?: JSONArray()
        val out = mutableListOf<Row>()
        fun add(item: JSONObject) {
            val entities = item.optJSONArray("entities")
            if (entities != null && item.optString("message").isEmpty()) {
                for (i in 0 until entities.length()) entities.optJSONObject(i)?.let(::add)
                return
            }
            val title = listOf("message", "title", "username")
                .firstNotNullOfOrNull {
                    item.optString(it).takeIf { value -> value.isNotEmpty() }
                }.orEmpty()
            if (title.isEmpty()) return
            val id = item.optString("id").ifEmpty { item.optString("entityId") }
            out.add(Row(id, title, item.optString("type")) {
                lifecycleScope.launch {
                    runCatching {
                        withContext(Dispatchers.IO) {
                            api.readNotification(id, item.optString("type")).awaitCall().string()
                        }
                    }.onSuccess { makeToast("已标为已读") }
                }
            })
        }
        for (i in 0 until data.length()) data.optJSONObject(i)?.let(::add)
        return out
    }

    private fun clearNotifications() {
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { api.clearNotificationCount().awaitCall().string() }
            }.onSuccess { makeToast("通知计数已清除") }
                .onFailure { makeToast(it.message ?: "操作失败") }
        }
    }

    private fun deleteNotifications() {
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { api.deleteAllNotifications().awaitCall().string() }
            }.onSuccess {
                makeToast("通知已删除")
                refresh()
            }.onFailure { makeToast(it.message ?: "删除失败") }
        }
    }

    private fun postSystemNotification(title: String, text: String) {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel("coolapk", "酷安通知", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val notification = NotificationCompat.Builder(this, "coolapk")
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .build()
        manager.notify((System.currentTimeMillis() % Int.MAX_VALUE).toInt(), notification)
    }

    private fun showDownloads() {
        val manager = getSystemService(DownloadManager::class.java)
        val rows = mutableListOf(
            Row("add", "新建下载", "输入文件 URL") { addDownload() }
        )
        var cursor: Cursor? = null
        runCatching {
            cursor = manager.query(DownloadManager.Query())
            val c = cursor!!
            val idIndex = c.getColumnIndex(DownloadManager.COLUMN_ID)
            val titleIndex = c.getColumnIndex(DownloadManager.COLUMN_TITLE)
            val statusIndex = c.getColumnIndex(DownloadManager.COLUMN_STATUS)
            val uriIndex = c.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI)
            while (c.moveToNext()) {
                val id = c.getLong(idIndex)
                val title = c.getString(titleIndex).orEmpty()
                val status = when (c.getInt(statusIndex)) {
                    DownloadManager.STATUS_SUCCESSFUL -> "已完成"
                    DownloadManager.STATUS_RUNNING -> "下载中"
                    DownloadManager.STATUS_PENDING -> "等待中"
                    DownloadManager.STATUS_PAUSED -> "已暂停"
                    else -> "失败"
                }
                val uri = c.getString(uriIndex).orEmpty()
                rows.add(Row(id.toString(), title.ifEmpty { "下载 $id" }, "$status · $uri") {
                    MaterialAlertDialogBuilder(this)
                        .setTitle(title)
                        .setItems(arrayOf("删除下载记录")) { _, _ ->
                            manager.remove(id)
                            refresh()
                        }
                        .show()
                })
            }
        }
        cursor?.close()
        setRows(rows)
    }

    private fun addDownload() {
        val input = EditText(this).apply {
            hint = "https://..."
            setSingleLine()
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("新建下载")
            .setView(input)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton("下载") { _, _ ->
                val url = input.text.toString().trim()
                if (url.isEmpty()) return@setPositiveButton
                val name = Uri.parse(url).lastPathSegment ?: "download.bin"
                val request = DownloadManager.Request(Uri.parse(url))
                    .setTitle(name)
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
                getSystemService(DownloadManager::class.java).enqueue(request)
                makeToast("已加入下载")
                refresh()
            }
            .show()
    }

    private fun showSettings() {
        val prefs = getSharedPreferences("app_settings", Context.MODE_PRIVATE)
        val startup = prefs.getInt("startup_tab", 0)
        val sidebar = prefs.getBoolean("sidebar_layout", false)
        val names = listOf("首页", "消息", "设置")
        setRows(
            listOf(
                Row("startup", "启动页", "当前：${names.getOrElse(startup) { names[0] }}") {
                    MaterialAlertDialogBuilder(this)
                        .setTitle("启动页")
                        .setItems(names.toTypedArray()) { _, which ->
                            prefs.edit().putInt("startup_tab", which).apply()
                            refresh()
                        }
                        .show()
                },
                Row("sidebar", "侧边栏布局", if (sidebar) "已开启（宽屏优先）" else "已关闭") {
                    prefs.edit().putBoolean("sidebar_layout", !sidebar).apply()
                    refresh()
                },
                Row(
                    "shortcuts",
                    "快捷键",
                    "Ctrl+1 首页 · Ctrl+2 消息 · Ctrl+3 设置 · Ctrl+N 发布"
                ) {},
                Row("notification", "系统通知", "通知中心读取到新通知时发送系统通知") {
                    tab = "notifications"
                    refresh()
                }
            )
        )
    }

    private fun showDiagnostics() {
        setRows(
            listOf(
                Row("log", "查看诊断日志", "最近 500 行 logcat") { showLog() },
                Row("export", "导出诊断日志", "分享文本日志") { exportLog() },
                Row("cache", "缓存占用", cacheSize()) {
                    MaterialAlertDialogBuilder(this)
                        .setTitle("清理缓存")
                        .setMessage(cacheSize())
                        .setNegativeButton(android.R.string.cancel, null)
                        .setPositiveButton("清理") { _, _ ->
                            cacheDir.deleteRecursively()
                            externalCacheDir?.deleteRecursively()
                            makeToast("缓存已清理")
                            refresh()
                        }
                        .show()
                }
            )
        )
    }

    private fun readLog(): String {
        return runCatching {
            val process = Runtime.getRuntime().exec(arrayOf("logcat", "-d", "-t", "500"))
            process.inputStream.bufferedReader().readText()
        }.getOrElse { it.message ?: "读取日志失败" }
    }

    private fun showLog() {
        lifecycleScope.launch {
            val text = withContext(Dispatchers.IO) { readLog() }
            MaterialAlertDialogBuilder(this@AccountCenterActivity)
                .setTitle("诊断日志")
                .setMessage(text.takeLast(12000))
                .setPositiveButton(android.R.string.ok, null)
                .show()
        }
    }

    private fun exportLog() {
        lifecycleScope.launch {
            val text = withContext(Dispatchers.IO) { readLog() }
            val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(android.content.Intent.EXTRA_SUBJECT, "c001apk 诊断日志")
                putExtra(android.content.Intent.EXTRA_TEXT, text)
            }
            startActivity(android.content.Intent.createChooser(intent, "导出诊断日志"))
        }
    }

    private fun cacheSize(): String {
        fun size(file: File?): Long {
            if (file == null || !file.exists()) return 0
            return if (file.isDirectory) file.listFiles().orEmpty().sumOf { size(it) }
            else file.length()
        }
        val mb = (size(cacheDir) + size(externalCacheDir)) / 1024.0 / 1024.0
        return "%.1f MB".format(mb)
    }

    private fun decodeName(value: String): String {
        return runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
