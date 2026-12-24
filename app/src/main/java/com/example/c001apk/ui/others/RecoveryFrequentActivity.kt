package com.example.c001apk.ui.others

import android.os.Bundle
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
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
import com.example.c001apk.util.NetWorkUtil
import com.example.c001apk.util.makeToast
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class RecoveryFrequentActivity : BaseActivity<ActivityCloudHistoryBinding>() {

    private data class Item(
        val title: String,
        val sub: String,
        val id: String,
        val url: String
    )

    private val mode by lazy { intent.getStringExtra("mode") ?: "frequent" }
    private val api by lazy {
        ApiServiceCreator.create<ApiService>(ServiceType.API_SERVICE)
    }
    private var items = emptyList<Item>()
    private var stage = "product"

    private val adapter = object : RecyclerView.Adapter<Holder>() {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val view = layoutInflater.inflate(
                android.R.layout.simple_list_item_2, parent, false
            )
            return Holder(view)
        }

        override fun getItemCount() = items.size

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val item = items[position]
            holder.title.text = item.title
            holder.sub.text = item.sub
            holder.sub.isVisible = item.sub.isNotEmpty()
            holder.itemView.setOnClickListener { onItem(item) }
        }
    }

    private class Holder(view: View) : RecyclerView.ViewHolder(view) {
        val title: TextView = view.findViewById(android.R.id.text1)
        val sub: TextView = view.findViewById(android.R.id.text2)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding.toolBar.title = if (mode == "recovery") "酷回收" else "我的常去"
        setSupportActionBar(binding.toolBar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.indicator.root.isVisible = false
        binding.recyclerView.layoutManager = LinearLayoutManager(this)
        binding.recyclerView.adapter = adapter
        binding.swipeRefresh.setOnRefreshListener {
            if (mode == "recovery") search("手机") else loadFrequent()
        }
        if (mode == "recovery") search("手机") else loadFrequent()
    }

    override fun onCreateOptionsMenu(menu: android.view.Menu): Boolean {
        if (mode == "recovery") menu.add(0, 1, 0, "搜索型号")
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) finish()
        if (item.itemId == 1) showSearch()
        return true
    }

    private fun update(list: List<Item>) {
        items = list
        adapter.notifyDataSetChanged()
        if (list.isEmpty()) makeToast("暂无数据")
    }

    private fun showSearch() {
        binding.swipeRefresh.isRefreshing = false
        val editText = EditText(this).apply {
            hint = "搜索型号，如 小米15"
            setSingleLine()
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("酷回收")
            .setView(editText)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton("搜索") { _, _ ->
                val keyword = editText.text.toString().trim()
                if (keyword.isNotEmpty()) search(keyword)
            }
            .show()
    }

    private fun search(keyword: String) {
        stage = "product"
        binding.toolBar.title = "酷回收"
        binding.swipeRefresh.isRefreshing = true
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    api.getSearch("product", "all", "default", keyword, null, null, 1, null)
                        .await()
                }
            }.onSuccess { response ->
                update(
                    response.data.orEmpty().mapNotNull { data ->
                        val id = data.id.orEmpty()
                        val title = data.title.orEmpty()
                        if (id.isEmpty() || title.isEmpty() ||
                            data.entityType !in listOf("product", "product_phone")) null
                        else Item(title, data.subTitle.orEmpty(), id, data.url.orEmpty())
                    }
                )
            }.onFailure {
                makeToast(it.message ?: "搜索失败")
            }
            binding.swipeRefresh.isRefreshing = false
        }
    }

    private fun onItem(item: Item) {
        when {
            mode == "frequent" -> {
                if (item.url.isNotEmpty()) NetWorkUtil.openLink(this, item.url, item.title)
                else makeToast("该入口暂无链接")
            }
            stage == "product" -> loadConfigs(item)
            else -> loadPrice(item)
        }
    }

    private fun loadConfigs(product: Item) {
        binding.swipeRefresh.isRefreshing = true
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    JSONObject(api.getSecondHandConfigs(product.id).await().string())
                }
            }.onSuccess { json ->
                val data = json.optJSONArray("data") ?: JSONArray()
                val list = buildList {
                    for (i in 0 until data.length()) {
                        val row = data.optJSONObject(i) ?: continue
                        val id = row.optString("configId").ifEmpty { row.optString("id") }
                        val title = row.optString("configTitle")
                            .ifEmpty { row.optString("title") }
                        if (id.isEmpty() || id == "0" || title.isEmpty()) continue
                        val sub = listOf(row.optString("ram"), row.optString("rom"))
                            .filter { it.isNotEmpty() && it != "null" }
                            .joinToString(" + ")
                        add(Item(title, sub, id, ""))
                    }
                }
                if (list.isNotEmpty()) {
                    stage = "config"
                    binding.toolBar.title = product.title
                }
                update(list)
            }.onFailure {
                makeToast(it.message ?: "读取配置失败")
            }
            binding.swipeRefresh.isRefreshing = false
        }
    }

    private fun loadPrice(config: Item) {
        binding.swipeRefresh.isRefreshing = true
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    JSONObject(api.getRecoveryPrice(config.id).await().string())
                }
            }.onSuccess { json ->
                val data = json.optJSONObject("data")
                val price = data?.optString("price").orEmpty()
                val url = data?.optString("url").orEmpty().ifEmpty {
                    "https://www.coolapk.com/link?url=https%3A%2F%2Fdiy.miwuhuishou.com%2F%23%2F&partner=miwuhuishou"
                }
                if (price.isEmpty() || price == "0" || price == "null") {
                    makeToast("暂无回收预估价格")
                } else {
                    MaterialAlertDialogBuilder(this@RecoveryFrequentActivity)
                        .setTitle("酷回收预估价格")
                        .setMessage("${config.title}\n¥$price")
                        .setNegativeButton(android.R.string.cancel, null)
                        .setPositiveButton("打开官方回收") { _, _ ->
                            NetWorkUtil.openLink(this@RecoveryFrequentActivity, url, "酷回收")
                        }
                        .show()
                }
            }.onFailure {
                makeToast(it.message ?: "读取回收价格失败")
            }
            binding.swipeRefresh.isRefreshing = false
        }
    }

    private fun loadFrequent() {
        binding.swipeRefresh.isRefreshing = true
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    api.getLoadConfig().await().string()
                }
            }.onSuccess { text ->
                val frequent = mutableListOf<Item>()
                collect(runCatching { JSONObject(text) }.getOrNull(), false, frequent)
                val list = frequent.distinctBy { it.title + it.url }
                if (list.isNotEmpty()) {
                    update(list)
                } else {
                    val all = mutableListOf<Item>()
                    collect(runCatching { JSONObject(text) }.getOrNull(), true, all)
                    update(all.distinctBy { it.title + it.url })
                }
            }.onFailure {
                makeToast(it.message ?: "加载失败")
            }
            binding.swipeRefresh.isRefreshing = false
        }
    }

    private fun collect(value: Any?, inFrequent: Boolean, out: MutableList<Item>) {
        when (value) {
            is JSONObject -> {
                val title = listOf("title", "name", "label")
                    .firstNotNullOfOrNull { value.optString(it).takeIf { s -> s.isNotEmpty() } }
                    .orEmpty()
                val frequent = inFrequent || title.contains("常去")
                val url = listOf("url", "actionUrl", "targetUrl", "link", "href")
                    .firstNotNullOfOrNull { value.optString(it).takeIf { s -> s.isNotEmpty() } }
                    .orEmpty()
                if (frequent && title.isNotEmpty() && !title.contains("常去") && url.isNotEmpty()) {
                    out.add(
                        Item(
                            title,
                            value.optString("subTitle").ifEmpty { value.optString("typeName") },
                            value.optString("id").ifEmpty { value.optString("entityId") },
                            url
                        )
                    )
                }
                val keys = value.keys()
                while (keys.hasNext()) collect(value.opt(keys.next()), frequent, out)
            }
            is JSONArray -> {
                for (i in 0 until value.length()) collect(value.opt(i), inFrequent, out)
            }
            is String -> {
                val text = value.trim()
                if (text.startsWith("{")) {
                    collect(runCatching { JSONObject(text) }.getOrNull(), inFrequent, out)
                } else if (text.startsWith("[")) {
                    collect(runCatching { JSONArray(text) }.getOrNull(), inFrequent, out)
                }
            }
        }
    }

    private suspend fun <T> Call<T>.await(): T = suspendCancellableCoroutine { continuation ->
        enqueue(object : Callback<T> {
            override fun onResponse(call: Call<T>, response: Response<T>) {
                val body = response.body()
                if (!continuation.isActive) return
                if (body != null) continuation.resume(body)
                else continuation.resumeWithException(
                    RuntimeException(response.errorBody()?.string() ?: "HTTP ${response.code()}")
                )
            }

            override fun onFailure(call: Call<T>, t: Throwable) {
                if (continuation.isActive) continuation.resumeWithException(t)
            }
        })
        continuation.invokeOnCancellation { cancel() }
    }
}
