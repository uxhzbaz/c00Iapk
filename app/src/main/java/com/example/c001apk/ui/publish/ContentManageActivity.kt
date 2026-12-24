package com.example.c001apk.ui.publish

import android.os.Bundle
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.c001apk.databinding.ActivityCloudHistoryBinding
import com.example.c001apk.logic.network.ApiService
import com.example.c001apk.logic.network.ApiServiceCreator
import com.example.c001apk.logic.network.ServiceType
import com.example.c001apk.ui.base.BaseActivity
import com.example.c001apk.ui.discover.awaitCall
import com.example.c001apk.ui.feed.FeedActivity
import com.example.c001apk.util.IntentUtil
import com.example.c001apk.util.PrefManager
import com.example.c001apk.util.makeToast
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class ContentManageActivity : BaseActivity<ActivityCloudHistoryBinding>() {

    private data class Row(val id: String, val title: String, val sub: String, val raw: JSONObject)

    private val mode by lazy { intent.getStringExtra("mode") ?: "mine" }
    private val feedId by lazy { intent.getStringExtra("feedId").orEmpty() }
    private val api by lazy { ApiServiceCreator.create<ApiService>(ServiceType.API_SERVICE) }
    private var rows = emptyList<Row>()
    private var page = 1
    private var loading = false
    private var ended = false

    private val adapter = object : RecyclerView.Adapter<Holder>() {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val root = LinearLayout(parent.context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(18), dp(14), dp(18), dp(14))
                layoutParams = RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
            val title = TextView(parent.context).apply { textSize = 16f; maxLines = 3 }
            val sub = TextView(parent.context).apply {
                textSize = 13f
                alpha = 0.65f
                maxLines = 2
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
            holder.itemView.setOnClickListener { actions(row) }
        }
    }

    private class Holder(view: View, val title: TextView, val sub: TextView) :
        RecyclerView.ViewHolder(view)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding.toolBar.title = when (mode) {
            "recycle" -> "内容回收站"
            "hidden" -> "隐藏的回复"
            else -> "我的动态管理"
        }
        setSupportActionBar(binding.toolBar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.indicator.root.isVisible = false
        binding.recyclerView.layoutManager = LinearLayoutManager(this)
        binding.recyclerView.adapter = adapter
        binding.recyclerView.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                val manager = recyclerView.layoutManager as LinearLayoutManager
                if (dy > 0 && manager.findLastVisibleItemPosition() >= rows.size - 4) load(false)
            }
        })
        binding.swipeRefresh.setOnRefreshListener { load(true) }
        if (mode == "hidden" && feedId.isEmpty()) askFeedId() else load(true)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) finish()
        return true
    }

    private fun askFeedId() {
        val input = EditText(this).apply {
            hint = "动态 ID"
            setSingleLine()
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("隐藏的回复")
            .setMessage("酷安接口需要指定动态 ID")
            .setView(input)
            .setNegativeButton(android.R.string.cancel) { _, _ -> finish() }
            .setPositiveButton("读取") { _, _ ->
                val id = input.text.toString().trim()
                if (id.isNotEmpty()) {
                    IntentUtil.startActivity<ContentManageActivity>(this) {
                        putExtra("mode", "hidden")
                        putExtra("feedId", id)
                    }
                    finish()
                }
            }
            .show()
    }

    private fun load(reset: Boolean) {
        if (loading || (!reset && ended)) return
        if (reset) {
            page = 1
            ended = false
        }
        loading = true
        binding.swipeRefresh.isRefreshing = true
        val currentPage = page
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { request(currentPage) }
            }.onSuccess { incoming ->
                val merged = if (reset) incoming else {
                    val seen = rows.map { it.id }.toSet()
                    rows + incoming.filter { it.id !in seen }
                }
                ended = incoming.isEmpty() || !reset && merged.size == rows.size
                rows = merged
                if (incoming.isNotEmpty()) page = currentPage + 1
                adapter.notifyDataSetChanged()
                if (rows.isEmpty()) makeToast("暂无内容")
            }.onFailure { makeToast(it.message ?: "加载失败") }
            loading = false
            binding.swipeRefresh.isRefreshing = false
        }
    }

    private suspend fun request(currentPage: Int): List<Row> {
        return when (mode) {
            "recycle" -> parseRows(api.getSpamFeedList(page = currentPage).awaitCall().string())
            "hidden" -> parseRows(api.getHiddenReplies(id = feedId, page = currentPage).awaitCall().string())
            else -> {
                if (!PrefManager.isLogin) return emptyList()
                val response = api.getUserFeed(PrefManager.uid, currentPage, null).awaitCall()
                response.data.orEmpty().map {
                    Row(
                        it.id.orEmpty(),
                        it.title?.ifEmpty { it.message.orEmpty() } ?: it.message.orEmpty(),
                        listOf(it.feedType, it.commentnum?.let { value -> "评论 $value" })
                            .filter { value -> !value.isNullOrEmpty() }.joinToString(" · "),
                        JSONObject()
                    )
                }
            }
        }
    }

    private fun parseRows(text: String): List<Row> {
        val root = JSONObject(text)
        val data = root.optJSONArray("data") ?: JSONArray()
        val out = mutableListOf<Row>()
        fun add(item: JSONObject) {
            val entities = item.optJSONArray("entities")
            if (entities != null && item.optString("message").isEmpty()) {
                for (i in 0 until entities.length()) entities.optJSONObject(i)?.let(::add)
                return
            }
            val title = listOf("message", "title", "message_title")
                .firstNotNullOfOrNull {
                    item.optString(it).takeIf { value -> value.isNotEmpty() }
                }.orEmpty()
            if (title.isEmpty()) return
            out.add(
                Row(
                    item.optString("id").ifEmpty { item.optString("entityId") },
                    title,
                    listOf(item.optString("username"), item.optString("feedType"))
                        .filter { it.isNotEmpty() }.joinToString(" · "),
                    item
                )
            )
        }
        for (i in 0 until data.length()) data.optJSONObject(i)?.let(::add)
        return out
    }

    private fun actions(row: Row) {
        val names = when (mode) {
            "hidden" -> arrayOf("恢复显示", "删除回复", "打开动态")
            "recycle" -> arrayOf("打开动态", "删除动态")
            else -> arrayOf("编辑", "主页置顶", "取消主页置顶", "隐藏回复", "删除动态", "打开动态")
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(row.title.take(60))
            .setItems(names) { _, which ->
                when (names[which]) {
                    "编辑" -> IntentUtil.startActivity<PublishActivity>(this) {
                        putExtra("editId", row.id)
                    }
                    "主页置顶" -> top(row, true)
                    "取消主页置顶" -> top(row, false)
                    "隐藏回复" -> IntentUtil.startActivity<ContentManageActivity>(this) {
                        putExtra("mode", "hidden")
                        putExtra("feedId", row.id)
                    }
                    "恢复显示" -> hideReply(row, false)
                    "删除回复" -> confirmDelete(row, true)
                    "删除动态" -> confirmDelete(row, false)
                    else -> IntentUtil.startActivity<FeedActivity>(this) {
                        putExtra("id", if (mode == "hidden") feedId else row.id)
                    }
                }
            }
            .show()
    }

    private fun top(row: Row, value: Boolean) {
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    if (value) api.addTopToNode("member", PrefManager.uid, row.id).awaitCall().string()
                    else api.cancelTopFromNode("member", PrefManager.uid, row.id).awaitCall().string()
                }
            }.onSuccess { makeToast(if (value) "已置顶到主页" else "已取消置顶") }
                .onFailure { makeToast(it.message ?: "操作失败") }
        }
    }

    private fun hideReply(row: Row, hidden: Boolean) {
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    if (hidden) api.hideReply(row.id).awaitCall().string()
                    else api.resumeHideReply(row.id).awaitCall().string()
                }
            }.onSuccess {
                makeToast("已恢复显示")
                load(true)
            }.onFailure { makeToast(it.message ?: "操作失败") }
        }
    }

    private fun confirmDelete(row: Row, reply: Boolean) {
        MaterialAlertDialogBuilder(this)
            .setTitle(if (reply) "删除回复" else "删除动态")
            .setMessage(row.title.take(120))
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton("删除") { _, _ ->
                lifecycleScope.launch {
                    runCatching {
                        withContext(Dispatchers.IO) {
                            if (reply) api.deleteReply(row.id).awaitCall().string()
                            else api.deleteFeed(row.id).awaitCall().string()
                        }
                    }.onSuccess {
                        makeToast("删除成功")
                        load(true)
                    }.onFailure { makeToast(it.message ?: "删除失败") }
                }
            }
            .show()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
