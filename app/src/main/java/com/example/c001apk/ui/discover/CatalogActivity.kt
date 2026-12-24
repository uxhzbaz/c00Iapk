package com.example.c001apk.ui.discover

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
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
import com.example.c001apk.ui.feed.FeedActivity
import com.example.c001apk.util.ImageUtil
import com.example.c001apk.util.IntentUtil
import com.example.c001apk.util.PrefManager
import com.example.c001apk.util.makeToast
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class CatalogActivity : BaseActivity<ActivityCloudHistoryBinding>() {

    private data class Row(
        val id: String,
        val title: String,
        val sub: String,
        val icon: String,
        val packageName: String,
        val raw: JSONObject
    )

    private val mode by lazy { intent.getStringExtra("mode") ?: "apps" }
    private val developer by lazy { intent.getStringExtra("developer").orEmpty() }
    private val apkType get() = if (mode == "games") "2" else "1"
    private val api by lazy { ApiServiceCreator.create<ApiService>(ServiceType.API_SERVICE) }
    private var rows = emptyList<Row>()
    private var tab = "rank"
    private var query = ""
    private var categoryId = ""
    private var categoryTitle = ""
    private var tag = ""
    private var sort = "default"
    private var page = 1
    private var loading = false
    private var ended = false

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
        binding.toolBar.title = when (mode) {
            "games" -> "游戏中心"
            "developer" -> developer
            "gifts" -> "游戏礼包"
            else -> "应用中心"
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
        load(true)
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        if (mode == "apps" || mode == "games") {
            menu.add(0, 1, 0, "排行")
            menu.add(0, 2, 0, "分类")
            menu.add(0, 3, 0, if (mode == "games") "游评" else "新品")
            menu.add(0, 4, 0, "搜索")
            menu.add(0, 5, 0, "排序")
        }
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            android.R.id.home -> finish()
            1 -> switchTab("rank")
            2 -> switchTab("categories")
            3 -> switchTab(if (mode == "games") "reviews" else "newest")
            4 -> askSearch()
            5 -> askSort()
        }
        return true
    }

    private fun switchTab(value: String) {
        tab = value
        query = ""
        categoryId = ""
        categoryTitle = ""
        tag = ""
        updateTitle()
        load(true)
    }

    private fun updateTitle() {
        binding.toolBar.title = when {
            query.isNotEmpty() -> "搜索：$query"
            categoryTitle.isNotEmpty() -> categoryTitle
            tab == "categories" -> if (mode == "games") "游戏分类" else "应用分类"
            tab == "newest" -> "酷酷新品"
            tab == "reviews" -> "酷友游评"
            mode == "games" -> "游戏中心"
            mode == "developer" -> developer
            mode == "gifts" -> "游戏礼包"
            else -> "应用中心"
        }
    }

    private fun askSearch() {
        val input = EditText(this).apply {
            hint = if (mode == "games") "搜索游戏" else "搜索应用"
            setSingleLine()
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("搜索")
            .setView(input)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton("搜索") { _, _ ->
                query = input.text.toString().trim()
                categoryId = ""
                categoryTitle = ""
                updateTitle()
                load(true)
            }
            .show()
    }

    private fun askSort() {
        val names = arrayOf("默认排序", "按关注数", "按评分", "按评论数", "按下载数", "按收录时间", "按更新时间")
        val values = arrayOf("default", "follow", "rating", "comment", "download", "pubdate", "lastupdate")
        MaterialAlertDialogBuilder(this)
            .setTitle("排序")
            .setItems(names) { _, which ->
                sort = values[which]
                load(true)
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
        val lastItem = if (reset) "" else rows.lastOrNull()?.id.orEmpty()
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { request(currentPage, lastItem) }
            }.onSuccess { incoming ->
                val merged = if (reset) incoming else {
                    val seen = rows.map { it.id + it.packageName + it.title }.toSet()
                    rows + incoming.filter { it.id + it.packageName + it.title !in seen }
                }
                ended = incoming.isEmpty() || merged.size == rows.size && !reset
                rows = merged
                if (incoming.isNotEmpty()) page = currentPage + 1
                adapter.notifyDataSetChanged()
                if (rows.isEmpty()) makeToast("暂无数据")
            }.onFailure {
                makeToast(it.message ?: "加载失败")
            }
            loading = false
            binding.swipeRefresh.isRefreshing = false
        }
    }

    private suspend fun request(currentPage: Int, lastItem: String): List<Row> {
        if (mode == "gifts") {
            return parseRows(
                api.getApkGiftList(currentPage, null, lastItem.ifEmpty { null }).awaitCall().string()
            )
        }
        if (mode == "developer") {
            return parseRows(
                api.searchApksByDeveloper(developer = developer, page = currentPage, lastItem = lastItem.ifEmpty { null })
                    .awaitCall().string()
            )
        }
        if (query.isNotEmpty()) {
            val response = api.getSearch(
                if (mode == "games") "game" else "apk",
                "all",
                sort,
                query,
                null,
                null,
                currentPage,
                lastItem.ifEmpty { null }
            ).awaitCall()
            return response.data.orEmpty().flatMap { data ->
                val children = data.entities.orEmpty()
                if (children.isEmpty()) listOf(data) else children.map { child ->
                    data.copy(
                        id = child.id,
                        title = child.title,
                        logo = child.logo,
                        entityType = child.entityType ?: data.entityType
                    )
                }
            }.filter { it.entityType == "apk" || !it.apkname.isNullOrEmpty() }
                .map {
                    Row(
                        it.id.orEmpty(),
                        it.title.orEmpty(),
                        listOf(it.subTitle, it.apkversionname, it.apksize)
                            .filter { value -> !value.isNullOrEmpty() }.joinToString(" · "),
                        it.logo.orEmpty(),
                        it.apkname.orEmpty(),
                        JSONObject()
                    )
                }
        }
        if (categoryId.isNotEmpty()) {
            val body = if (tag.isEmpty()) {
                api.getApkCategoryIndex(
                    apkType, sort, currentPage, lastItem.ifEmpty { null }, catId = categoryId
                ).awaitCall()
            } else {
                api.getApkCategoryTag(
                    apkType, sort, currentPage, lastItem.ifEmpty { null }, tag = tag
                ).awaitCall()
            }
            return parseRows(body.string())
        }
        return when (tab) {
            "categories" -> if (currentPage == 1) {
                parseRows(api.getApkCategories(apkType).awaitCall().string())
            } else emptyList()
            "newest" -> parseRows(
                api.getDataListRaw("#/apk/newestList", "酷酷新品", "", lastItem.ifEmpty { null }, currentPage)
                    .awaitCall().string()
            )
            "reviews" -> {
                val response = api.getSearch(
                    "feed", "all", "default", "游戏评测", null, null, currentPage, null
                ).awaitCall()
                response.data.orEmpty().map {
                    Row(
                        it.id.orEmpty(),
                        it.title?.ifEmpty { it.message.orEmpty() } ?: it.message.orEmpty(),
                        it.username.orEmpty(),
                        it.pic.orEmpty(),
                        "",
                        JSONObject().put("feedId", it.id.orEmpty())
                    )
                }
            }
            else -> parseRows(
                api.getApkRankList(apkType, currentPage, lastItem.ifEmpty { null })
                    .awaitCall().string()
            )
        }
    }

    private fun parseRows(text: String): List<Row> {
        val root = JSONObject(text)
        val rawData = root.optJSONArray("data")
        if ((rawData == null || rawData.length() == 0) &&
            root.optString("message").isNotEmpty()
        ) {
            throw IllegalStateException(root.optString("message"))
        }
        val data = rawData
            ?: root.optJSONObject("data")?.let { obj ->
                obj.optJSONArray("list") ?: obj.optJSONArray("entities")
                    ?: JSONArray().put(obj)
            } ?: JSONArray()
        val out = mutableListOf<Row>()
        fun add(item: JSONObject) {
            val entities = item.optJSONArray("entities")
            if (entities != null && item.optString("entityType") != "apk" &&
                item.optString("apkname").isEmpty()
            ) {
                for (i in 0 until entities.length()) entities.optJSONObject(i)?.let(::add)
                return
            }
            val title = listOf("title", "giftName", "name", "apkTitle", "giftTitle", "message")
                .firstNotNullOfOrNull { item.optString(it).takeIf { value -> value.isNotEmpty() } }
                .orEmpty()
            if (title.isEmpty()) return
            val stock = if (mode == "gifts") {
                val total = item.optInt("totalCount", item.optInt("total_count"))
                val used = item.optInt("useCount", item.optInt("use_count"))
                if (total > 0) "剩余 ${(total - used).coerceAtLeast(0)} / $total" else ""
            } else ""
            val sub = listOf(
                stock,
                item.optString("subTitle"),
                item.optString("description"),
                item.optString("apkversionname"),
                item.optString("version"),
                item.optString("apksize"),
                item.optString("developer")
            ).filter { it.isNotEmpty() && it != "null" }.distinct().joinToString(" · ")
            val icon = listOf("logo", "icon", "pic", "cover", "apkIcon")
                .firstNotNullOfOrNull { item.optString(it).takeIf { value -> value.isNotEmpty() } }
                .orEmpty()
            out.add(
                Row(
                    item.optString("id").ifEmpty { item.optString("entityId") }
                        .ifEmpty { item.optString("docId") },
                    title,
                    sub,
                    icon,
                    item.optString("apkname").ifEmpty { item.optString("packageName") },
                    item
                )
            )
        }
        for (i in 0 until data.length()) data.optJSONObject(i)?.let(::add)
        return out
    }

    private fun onRow(row: Row) {
        when {
            mode == "gifts" -> claimGift(row)
            tab == "categories" && categoryId.isEmpty() && query.isEmpty() -> openCategory(row)
            tab == "reviews" -> IntentUtil.startActivity<FeedActivity>(this) {
                putExtra("id", row.raw.optString("feedId").ifEmpty { row.id })
            }
            row.packageName.isNotEmpty() -> IntentUtil.startActivity<AppActivity>(this) {
                putExtra("id", row.packageName)
            }
            row.id.isNotEmpty() -> IntentUtil.startActivity<AppActivity>(this) {
                putExtra("id", row.id)
            }
        }
    }

    private fun openCategory(row: Row) {
        val tags = row.raw.optJSONArray("tagList")
        val values = buildList {
            add("")
            if (tags != null) {
                for (i in 0 until tags.length()) {
                    val value = tags.optString(i)
                    if (value.isNotEmpty() && value !in this) add(value)
                }
            }
        }
        if (values.size <= 1) {
            categoryId = row.id
            categoryTitle = row.title
            tag = ""
            updateTitle()
            load(true)
            return
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(row.title)
            .setItems(values.map { it.ifEmpty { "全部" } }.toTypedArray()) { _, which ->
                categoryId = row.id
                categoryTitle = if (values[which].isEmpty()) row.title else values[which]
                tag = values[which]
                updateTitle()
                load(true)
            }
            .show()
    }

    private fun claimGift(row: Row) {
        if (!PrefManager.isLogin) {
            makeToast("请先登录")
            return
        }
        val docId = row.raw.optString("docId").ifEmpty { row.id }
        if (docId.isEmpty()) return
        MaterialAlertDialogBuilder(this)
            .setTitle(row.title)
            .setMessage(row.sub.ifEmpty { "领取这个礼包？" })
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton("领取") { _, _ ->
                lifecycleScope.launch {
                    runCatching {
                        withContext(Dispatchers.IO) {
                            api.claimApkGift(docId).awaitCall().string()
                        }
                    }.onSuccess { text ->
                        val data = JSONObject(text).optJSONObject("data")
                        val code = listOf("gift_data", "giftData", "code")
                            .firstNotNullOfOrNull {
                                data?.optString(it)?.takeIf { value -> value.isNotEmpty() }
                            }.orEmpty()
                        makeToast(if (code.isEmpty()) "领取成功" else "兑换码：$code")
                        load(true)
                    }.onFailure {
                        makeToast(it.message ?: "领取失败")
                    }
                }
            }
            .show()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
