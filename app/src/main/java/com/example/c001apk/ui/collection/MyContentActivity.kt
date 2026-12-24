package com.example.c001apk.ui.collection

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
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
import com.example.c001apk.ui.app.AppActivity
import com.example.c001apk.ui.base.BaseActivity
import com.example.c001apk.ui.carousel.CarouselActivity
import com.example.c001apk.ui.discover.awaitCall
import com.example.c001apk.ui.feed.FeedActivity
import com.example.c001apk.util.ImageUtil
import com.example.c001apk.util.IntentUtil
import com.example.c001apk.util.NetWorkUtil
import com.example.c001apk.util.PrefManager
import com.example.c001apk.util.makeToast
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class MyContentActivity : BaseActivity<ActivityCloudHistoryBinding>() {

    private data class Row(
        val id: String,
        val title: String,
        val sub: String,
        val icon: String,
        val url: String,
        val raw: JSONObject
    )

    private val api by lazy { ApiServiceCreator.create<ApiService>(ServiceType.API_SERVICE) }
    private var rows = emptyList<Row>()
    private var tab = "albums"
    private var page = 1
    private var loading = false
    private var ended = false
    private val tabs = listOf(
        "albums" to "专辑",
        "votes" to "投票",
        "gifts" to "礼包",
        "plugins" to "插件",
        "dyh" to "看点号",
        "questions" to "关注的问题",
        "forums" to "关注的论坛",
        "collections" to "关注的收藏单",
        "contacts" to "最近联系人"
    )

    private val adapter = object : RecyclerView.Adapter<Holder>() {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val root = LinearLayout(parent.context).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(dp(16), dp(12), dp(16), dp(12))
                layoutParams = RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
            val icon = ImageView(parent.context).apply {
                layoutParams = LinearLayout.LayoutParams(dp(52), dp(52))
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            val texts = LinearLayout(parent.context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    .apply { marginStart = dp(14) }
            }
            val title = TextView(parent.context).apply { textSize = 16f; maxLines = 2 }
            val sub = TextView(parent.context).apply {
                textSize = 13f
                alpha = 0.65f
                maxLines = 3
                setPadding(0, dp(3), 0, 0)
            }
            texts.addView(title)
            texts.addView(sub)
            root.addView(icon)
            root.addView(texts)
            return Holder(root, icon, title, sub)
        }

        override fun getItemCount() = rows.size

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val row = rows[position]
            holder.title.text = row.title
            holder.sub.text = row.sub
            holder.sub.isVisible = row.sub.isNotEmpty()
            holder.icon.isVisible = row.icon.isNotEmpty()
            if (row.icon.isNotEmpty()) ImageUtil.showIMG(holder.icon, row.icon)
            holder.itemView.setOnClickListener { onRow(row) }
            holder.itemView.setOnLongClickListener {
                actions(row)
                true
            }
        }
    }

    private class Holder(
        view: View,
        val icon: ImageView,
        val title: TextView,
        val sub: TextView
    ) : RecyclerView.ViewHolder(view)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tab = intent.getStringExtra("tab") ?: "albums"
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
        updateTitle()
        load(true)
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
                updateTitle()
                load(true)
            }
        }
        return true
    }

    private fun updateTitle() {
        binding.toolBar.title = "我的" + tabs.firstOrNull { it.first == tab }?.second.orEmpty()
    }

    private fun load(reset: Boolean) {
        if (loading || (!reset && ended)) return
        if (!PrefManager.isLogin) {
            makeToast("请先登录")
            return
        }
        if (reset) {
            page = 1
            ended = false
        }
        loading = true
        binding.swipeRefresh.isRefreshing = true
        val currentPage = page
        val lastItem = if (reset) "" else rows.lastOrNull()?.id.orEmpty()
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { request(currentPage, lastItem) }
            }.onSuccess { incoming ->
                val merged = if (reset) incoming else {
                    val seen = rows.map { it.id + it.title }.toSet()
                    rows + incoming.filter { it.id + it.title !in seen }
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

    private suspend fun request(currentPage: Int, lastItem: String): List<Row> {
        return when (tab) {
            "albums" -> parseRows(api.getUserAlbums(PrefManager.uid, currentPage).awaitCall().string())
            "gifts" -> parseRows(
                api.getMyGiftList(PrefManager.uid, currentPage, lastItem).awaitCall().string()
            )
            "dyh" -> parseRows(api.getEditorDyhList(page = currentPage).awaitCall().string())
            "votes" -> pageRows("#/feed/voteList?uid=${PrefManager.uid}", "我的投票", currentPage, lastItem)
            "plugins" -> pageRows("#/apk/pluginList?uid=${PrefManager.uid}", "我的插件", currentPage, lastItem)
            "questions" -> pageRows("#/feed/questionFollowList", "我关注的问题", currentPage, lastItem)
            "forums" -> pageRows("#/product/followProductList", "我关注的论坛", currentPage, lastItem)
            "collections" -> pageRows("#/collection/followList", "我关注的收藏单", currentPage, lastItem)
            else -> pageRows("#/message/recentList", "最近联系人", currentPage, lastItem)
        }
    }

    private suspend fun pageRows(
        url: String,
        title: String,
        currentPage: Int,
        lastItem: String
    ): List<Row> {
        return parseRows(
            api.getDataListRaw(url, title, "", lastItem.ifEmpty { null }, currentPage)
                .awaitCall().string()
        )
    }

    private fun parseRows(text: String): List<Row> {
        val root = JSONObject(text)
        val data = root.optJSONArray("data") ?: JSONArray()
        val out = mutableListOf<Row>()
        fun add(item: JSONObject) {
            val entities = item.optJSONArray("entities")
            if (entities != null && item.optString("title").isEmpty() &&
                item.optString("message").isEmpty()
            ) {
                for (i in 0 until entities.length()) entities.optJSONObject(i)?.let(::add)
                return
            }
            val title = listOf("title", "name", "username", "message")
                .firstNotNullOfOrNull {
                    item.optString(it).takeIf { value -> value.isNotEmpty() }
                }.orEmpty()
            if (title.isEmpty()) return
            val code = listOf("gift_data", "giftData", "code")
                .firstNotNullOfOrNull {
                    item.optString(it).takeIf { value -> value.isNotEmpty() }
                }.orEmpty()
            val sub = listOf(
                if (code.isEmpty()) "" else "兑换码 $code",
                item.optString("description"),
                item.optString("intro"),
                item.optString("subTitle"),
                item.optString("entityType")
            ).filter { it.isNotEmpty() && it != "null" }.distinct().joinToString(" · ")
            val icon = listOf("logo", "icon", "pic", "cover", "userAvatar")
                .firstNotNullOfOrNull {
                    item.optString(it).takeIf { value -> value.isNotEmpty() }
                }.orEmpty()
            out.add(
                Row(
                    item.optString("id").ifEmpty { item.optString("entityId") }
                        .ifEmpty { item.optString("docId") },
                    title,
                    sub,
                    icon.substringBefore(","),
                    item.optString("url"),
                    item
                )
            )
        }
        for (i in 0 until data.length()) data.optJSONObject(i)?.let(::add)
        return out
    }

    private fun onRow(row: Row) {
        when {
            tab == "albums" -> IntentUtil.startActivity<CarouselActivity>(this) {
                putExtra("url", "#/album/detail?id=${row.id}")
                putExtra("title", row.title)
            }
            tab == "plugins" -> {
                val pkg = row.raw.optString("apkname").ifEmpty { row.id }
                IntentUtil.startActivity<AppActivity>(this) { putExtra("id", pkg) }
            }
            tab in listOf("votes", "questions") -> {
                IntentUtil.startActivity<FeedActivity>(this) { putExtra("id", row.id) }
            }
            row.url.isNotEmpty() -> NetWorkUtil.openLink(this, row.url, row.title)
            else -> MaterialAlertDialogBuilder(this)
                .setTitle(row.title)
                .setMessage(row.sub.ifEmpty { "暂无详情" })
                .setPositiveButton(android.R.string.ok, null)
                .show()
        }
    }

    private fun actions(row: Row) {
        if (tab != "gifts") {
            onRow(row)
            return
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(row.title)
            .setItems(arrayOf("查看兑换码", "删除礼包记录")) { _, which ->
                if (which == 0) onRow(row) else deleteGift(row)
            }
            .show()
    }

    private fun deleteGift(row: Row) {
        val docId = row.raw.optString("docId").ifEmpty { row.id }
        val gift = row.raw.optString("gift_data").ifEmpty { row.raw.optString("giftData") }
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    api.deleteMyGift(docId, gift).awaitCall().string()
                }
            }.onSuccess {
                makeToast("已删除")
                load(true)
            }.onFailure { makeToast(it.message ?: "删除失败") }
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
