package com.example.c001apk.ui.web

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.c001apk.databinding.ActivityCloudHistoryBinding
import com.example.c001apk.ui.base.BaseActivity
import com.example.c001apk.util.makeToast
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.net.NetworkInterface

class WebAccessActivity : BaseActivity<ActivityCloudHistoryBinding>() {

    private data class Row(val title: String, val sub: String, val action: () -> Unit)

    private var rows = emptyList<Row>()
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
            val title = TextView(parent.context).apply { textSize = 17f }
            val sub = TextView(parent.context).apply {
                textSize = 13f
                alpha = 0.65f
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
            holder.itemView.setOnClickListener { row.action() }
            holder.itemView.setOnLongClickListener {
                val text = row.sub.lineSequence().firstOrNull().orEmpty()
                if (text.startsWith("http") || row.title == "访问令牌") {
                    val clipboard = holder.itemView.context
                        .getSystemService(ClipboardManager::class.java)
                    clipboard.setPrimaryClip(ClipData.newPlainText(row.title, text))
                    makeToast("已复制")
                    true
                } else false
            }
        }
    }

    private class Holder(view: View, val title: TextView, val sub: TextView) :
        RecyclerView.ViewHolder(view)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding.toolBar.title = "Web 访问"
        setSupportActionBar(binding.toolBar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.indicator.root.isVisible = false
        binding.recyclerView.layoutManager = LinearLayoutManager(this)
        binding.recyclerView.adapter = adapter
        binding.swipeRefresh.setOnRefreshListener { refresh() }
        refresh()
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) finish()
        return true
    }

    private fun refresh() {
        binding.swipeRefresh.isRefreshing = false
        val prefs = getSharedPreferences("web_access", Context.MODE_PRIVATE)
        val lan = prefs.getBoolean("lan", false)
        val port = prefs.getInt("port", 8765)
        rows = listOf(
            Row(
                if (LocalWebServer.running) "停止 Web 服务" else "开启 Web 服务",
                if (LocalWebServer.running) "正在运行，端口 ${LocalWebServer.port}"
                else "默认仅本机，令牌鉴权，只读"
            ) {
                if (LocalWebServer.running) {
                    LocalWebServer.stop()
                    makeToast("Web 服务已停止")
                } else {
                    val ok = LocalWebServer.start(lan, port)
                    makeToast(if (ok) "Web 服务已开启" else "开启失败，端口可能被占用")
                }
                refresh()
            },
            Row("局域网访问", if (lan) "已允许同一局域网设备访问" else "仅本机 127.0.0.1") {
                prefs.edit().putBoolean("lan", !lan).apply()
                if (LocalWebServer.running) LocalWebServer.stop()
                refresh()
            },
            Row("端口", port.toString()) {
                val input = EditText(this).apply {
                    setText(port.toString())
                    inputType = android.text.InputType.TYPE_CLASS_NUMBER
                }
                MaterialAlertDialogBuilder(this)
                    .setTitle("端口")
                    .setView(input)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton("保存") { _, _ ->
                        val value = input.text.toString().toIntOrNull()
                        if (value != null && value in 1024..65535) {
                            prefs.edit().putInt("port", value).apply()
                            if (LocalWebServer.running) LocalWebServer.stop()
                            refresh()
                        } else {
                            makeToast("端口需在 1024 到 65535 之间")
                        }
                    }
                    .show()
            },
            Row(
                "访问地址",
                if (LocalWebServer.running) addresses().joinToString("\n") + "\n长按复制" else "开启服务后显示"
            ) {},
            Row(
                "访问令牌",
                if (LocalWebServer.running) LocalWebServer.token else "开启服务后生成，每次启动更换"
            ) {}
        )
        adapter.notifyDataSetChanged()
    }

    private fun addresses(): List<String> {
        val result = mutableListOf(
            "http://127.0.0.1:${LocalWebServer.port}/?token=${LocalWebServer.token}"
        )
        if (LocalWebServer.lanEnabled) {
            runCatching {
                NetworkInterface.getNetworkInterfaces().toList()
                    .filter { it.isUp && !it.isLoopback }
                    .flatMap { it.inetAddresses.toList() }
                    .filter { !it.isLoopbackAddress && it.hostAddress?.contains(":") == false }
                    .forEach {
                        result.add(
                            "http://${it.hostAddress}:${LocalWebServer.port}/?token=${LocalWebServer.token}"
                        )
                    }
            }
        }
        return result
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
