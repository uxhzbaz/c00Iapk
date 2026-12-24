package com.example.c001apk.ui.collection

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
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
import com.example.c001apk.ui.base.BaseActivity
import com.example.c001apk.ui.discover.awaitCall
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

class CollectionManageActivity : BaseActivity<ActivityCloudHistoryBinding>() {

    private data class Row(
        val id: String,
        val itemId: String,
        val title: String,
        val sub: String,
        val icon: String,
        val raw: JSONObject
    )

    private val api by lazy { ApiServiceCreator.create<ApiService>(ServiceType.API_SERVICE) }
    private var rows = emptyList<Row>()
    private var collectionId = ""
    private var collectionTitle = ""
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
                layoutParams = LinearLayout.LayoutParams(dp(56), dp(56))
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
        collectionId = intent.getStringExtra("collectionId").orEmpty()
        collectionTitle = intent.getStringExtra("title").orEmpty()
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
        if (collectionId.isEmpty()) {
            menu.add(0, 1, 0, "新建收藏单")
        } else {
            menu.add(0, 2, 0, "清理失效")
            menu.add(0, 3, 0, "导出")
        }
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            android.R.id.home -> finish()
            1 -> editCollection(null)
            2 -> clearInvalid()
            3 -> exportCollection()
        }
        return true
    }

    private fun updateTitle() {
        binding.toolBar.title = collectionTitle.ifEmpty { "收藏单管理" }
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
                withContext(Dispatchers.IO) {
                    if (collectionId.isEmpty()) {
                        val own = parseRows(
                            api.getCollectionList("", page = currentPage, firstItem = "", lastItem = lastItem).awaitCall().string()
                        )
                        val byUid = parseRows(
                            api.getCollectionList(PrefManager.uid, page = currentPage, firstItem = "", lastItem = lastItem).awaitCall().string()
                        )
                        (own + byUid).distinctBy { it.id }
                    } else {
                        parseRows(
                            api.getCollectionItems(
                                collectionId, currentPage, "", lastItem
                            ).awaitCall().string()
                        )
                    }
                }
            }.onSuccess { incoming ->
                val merged = if (reset) incoming else {
                    val seen = rows.map { it.id + it.itemId }.toSet()
                    rows + incoming.filter { it.id + it.itemId !in seen }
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

    private fun parseRows(text: String): List<Row> {
        val root = JSONObject(text)
        val data = root.optJSONArray("data") ?: JSONArray()
        val out = mutableListOf<Row>()
        fun add(item: JSONObject) {
            val entities = item.optJSONArray("entities")
            if (entities != null && item.optString("entityType") != "collection" &&
                item.optString("message").isEmpty()
            ) {
                for (i in 0 until entities.length()) entities.optJSONObject(i)?.let(::add)
                return
            }
            val title = listOf("title", "name", "message")
                .firstNotNullOfOrNull {
                    item.optString(it).takeIf { value -> value.isNotEmpty() }
                }.orEmpty()
            if (title.isEmpty()) return
            val collectionItem = item.optJSONObject("collectionItem")
            val itemId = collectionItem?.optString("id").orEmpty()
                .ifEmpty { item.optString("collectionItemId") }
            val isOpen = item.optInt("isOpen", item.optInt("is_open", 1))
            val sub = listOf(
                item.optString("description"),
                item.optString("username"),
                if (collectionId.isEmpty()) if (isOpen == 0) "私密" else "公开" else "",
                item.optString("itemNum").takeIf { it.isNotEmpty() }?.let { "$it 条" }.orEmpty()
            ).filter { it.isNotEmpty() && it != "null" }.distinct().joinToString(" · ")
            val icon = listOf("cover", "coverPic", "pic", "logo")
                .firstNotNullOfOrNull {
                    item.optString(it).takeIf { value -> value.isNotEmpty() }
                }.orEmpty()
            out.add(
                Row(
                    item.optString("id").ifEmpty { item.optString("entityId") },
                    itemId,
                    title,
                    sub,
                    icon.substringBefore(","),
                    item
                )
            )
        }
        for (i in 0 until data.length()) data.optJSONObject(i)?.let(::add)
        return out
    }

    private fun onRow(row: Row) {
        if (collectionId.isEmpty()) {
            IntentUtil.startActivity<CollectionManageActivity>(this) {
                putExtra("collectionId", row.id)
                putExtra("title", row.title)
            }
        } else {
            IntentUtil.startActivity<FeedActivity>(this) { putExtra("id", row.id) }
        }
    }

    private fun actions(row: Row) {
        val names = if (collectionId.isEmpty()) {
            arrayOf("打开", "编辑", "删除", "关注", "取消关注")
        } else {
            arrayOf("打开", "置顶", "取消置顶", "转移到其他收藏单", "移除")
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(row.title.take(60))
            .setItems(names) { _, which ->
                when (names[which]) {
                    "打开" -> onRow(row)
                    "编辑" -> editCollection(row)
                    "删除" -> deleteCollection(row)
                    "关注" -> follow(row, true)
                    "取消关注" -> follow(row, false)
                    "置顶" -> topItem(row, true)
                    "取消置顶" -> topItem(row, false)
                    "转移到其他收藏单" -> transfer(row)
                    "移除" -> removeItem(row)
                }
            }
            .show()
    }

    private fun editCollection(row: Row?) {
        val title = EditText(this).apply {
            hint = "标题"
            setText(row?.title.orEmpty())
        }
        val description = EditText(this).apply {
            hint = "描述"
            setText(row?.raw?.optString("description").orEmpty())
        }
        val cover = EditText(this).apply {
            hint = "封面图片 URL"
            setText(row?.icon.orEmpty())
        }
        val open = CheckBox(this).apply {
            text = "公开"
            isChecked = row?.raw?.optInt("isOpen", 1) != 0
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(title)
            addView(description)
            addView(cover)
            addView(open)
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(if (row == null) "新建收藏单" else "编辑收藏单")
            .setView(root)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton("保存") { _, _ ->
                lifecycleScope.launch {
                    runCatching {
                        withContext(Dispatchers.IO) {
                            if (row == null) {
                                api.createCollection(
                                    title.text.toString().trim(),
                                    description.text.toString().trim(),
                                    cover.text.toString().trim(),
                                    if (open.isChecked) 1 else 0
                                ).awaitCall().string()
                            } else {
                                api.updateCollection(
                                    row.id,
                                    title.text.toString().trim(),
                                    description.text.toString().trim(),
                                    cover.text.toString().trim(),
                                    if (open.isChecked) 1 else 0
                                ).awaitCall().string()
                            }
                        }
                    }.onSuccess {
                        makeToast("已保存")
                        load(true)
                    }.onFailure { makeToast(it.message ?: "保存失败") }
                }
            }
            .show()
    }

    private fun deleteCollection(row: Row) {
        MaterialAlertDialogBuilder(this)
            .setTitle("删除收藏单")
            .setMessage(row.title)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton("删除") { _, _ ->
                lifecycleScope.launch {
                    runCatching {
                        withContext(Dispatchers.IO) {
                            api.deleteCollection(row.id).awaitCall().string()
                        }
                    }.onSuccess {
                        makeToast("已删除")
                        load(true)
                    }.onFailure { makeToast(it.message ?: "删除失败") }
                }
            }
            .show()
    }

    private fun follow(row: Row, value: Boolean) {
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    if (value) api.followCollection(row.id).awaitCall().string()
                    else api.unfollowCollection(row.id).awaitCall().string()
                }
            }.onSuccess { makeToast(if (value) "已关注" else "已取消关注") }
                .onFailure { makeToast(it.message ?: "操作失败") }
        }
    }

    private fun topItem(row: Row, value: Boolean) {
        if (row.itemId.isEmpty()) {
            makeToast("缺少收藏条目 ID")
            return
        }
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    api.topCollectionItem(row.itemId, if (value) 1 else 0).awaitCall().string()
                }
            }.onSuccess {
                makeToast(if (value) "已置顶" else "已取消置顶")
                load(true)
            }.onFailure { makeToast(it.message ?: "操作失败") }
        }
    }

    private fun removeItem(row: Row) {
        if (row.itemId.isEmpty()) {
            makeToast("缺少收藏条目 ID")
            return
        }
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    api.removeCollectionItem(row.itemId).awaitCall().string()
                }
            }.onSuccess {
                makeToast("已移除")
                load(true)
            }.onFailure { makeToast(it.message ?: "移除失败") }
        }
    }

    private fun transfer(row: Row) {
        lifecycleScope.launch {
            val collections = runCatching {
                withContext(Dispatchers.IO) {
                    parseRows(api.getCollectionList(PrefManager.uid, page = 1, firstItem = "", lastItem = "").awaitCall().string())
                }
            }.getOrDefault(emptyList()).filter { it.id != collectionId }
            if (collections.isEmpty()) {
                makeToast("没有其他收藏单")
                return@launch
            }
            MaterialAlertDialogBuilder(this@CollectionManageActivity)
                .setTitle("转移到")
                .setItems(collections.map { it.title }.toTypedArray()) { _, which ->
                    val target = collections[which]
                    lifecycleScope.launch {
                        runCatching {
                            withContext(Dispatchers.IO) {
                                api.updateCollectionItem(
                                    target.id, collectionId, row.id, "feed", ""
                                ).awaitCall()
                            }
                        }.onSuccess {
                            makeToast("已转移到 ${target.title}")
                            load(true)
                        }.onFailure { makeToast(it.message ?: "转移失败") }
                    }
                }
                .show()
        }
    }

    private fun clearInvalid() {
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    api.clearCollectionInvalid(collectionId).awaitCall().string()
                }
            }.onSuccess {
                makeToast("已提交清理失效内容")
                load(true)
            }.onFailure { makeToast(it.message ?: "清理失败") }
        }
    }

    private fun exportCollection() {
        val data = JSONArray()
        rows.forEach { row ->
            data.put(
                JSONObject()
                    .put("id", row.id)
                    .put("itemId", row.itemId)
                    .put("title", row.title)
                    .put("url", "https://www.coolapk1s.com/feed/${row.id}")
            )
        }
        val text = JSONObject()
            .put("collectionId", collectionId)
            .put("title", collectionTitle)
            .put("items", data)
            .toString(2)
        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(android.content.Intent.EXTRA_SUBJECT, collectionTitle)
            putExtra(android.content.Intent.EXTRA_TEXT, text)
        }
        startActivity(android.content.Intent.createChooser(intent, "导出收藏单"))
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
