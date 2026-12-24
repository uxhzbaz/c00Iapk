package com.example.c001apk.ui.market

import android.content.Context
import android.os.Bundle
import android.text.InputType
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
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
import com.example.c001apk.ui.topic.TopicActivity
import com.example.c001apk.util.ExpressiveUi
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

class MarketActivity : BaseActivity<ActivityCloudHistoryBinding>() {

    private data class Row(
        val id: String,
        val title: String,
        val sub: String,
        val icon: String,
        val url: String,
        val raw: JSONObject
    )

    private val mode by lazy { intent.getStringExtra("mode") ?: "digital" }
    private val api by lazy { ApiServiceCreator.create<ApiService>(ServiceType.API_SERVICE) }
    private var rows = emptyList<Row>()
    private var tab = ""
    private var query = ""
    private var parentId = ""
    private var parentTitle = ""
    private var page = 1
    private var loading = false
    private var ended = false

    private val tabs: List<Pair<String, String>>
        get() = when (mode) {
            "digital" -> listOf("brand" to "品牌", "category" to "分类", "selector" to "选机", "compare" to "对比")
            "goods" -> listOf("home" to "推荐", "lists" to "清单", "ranking" to "好价榜", "store" to "商家", "mine" to "我的好物")
            "events" -> listOf("events" to "活动", "live" to "直播")
            "albums" -> listOf("albums" to "专辑", "anylist" to "AnyList")
            else -> listOf("feed" to "闲置", "brands" to "品牌型号", "city" to "同城", "mine" to "我的交易")
        }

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
                maxLines = 4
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
            holder.itemView.background = ExpressiveUi.segmentedBackground(
                position, rows.size, 0xFFF2F5F2.toInt(), dp(24).toFloat(), dp(6).toFloat()
            )
            (holder.itemView.layoutParams as? RecyclerView.LayoutParams)?.apply {
                leftMargin = dp(16)
                rightMargin = dp(16)
                topMargin = dp(2)
                bottomMargin = dp(2)
            }
            ExpressiveUi.pressAnimation(holder.itemView)
            holder.itemView.setOnClickListener { onRow(row) }
            holder.itemView.setOnLongClickListener {
                onLongRow(row)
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
        tab = tabs.first().first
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
        menu.add(0, 101, 101, "搜索")
        if (mode == "secondhand") menu.add(0, 102, 102, "发布闲置")
        if (mode == "albums") menu.add(0, 103, 103, "新建清单")
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when {
            item.itemId == android.R.id.home -> finish()
            item.itemId in 1..tabs.size -> {
                tab = tabs[item.itemId - 1].first
                query = ""
                parentId = ""
                parentTitle = ""
                updateTitle()
                load(true)
            }
            item.itemId == 101 -> askSearch()
            item.itemId == 102 -> publishSecondHand()
            item.itemId == 103 -> createAnyList()
        }
        return true
    }

    private fun updateTitle() {
        binding.toolBar.title = when {
            parentTitle.isNotEmpty() -> parentTitle
            query.isNotEmpty() -> "搜索：$query"
            else -> when (mode) {
                "digital" -> "数码库"
                "goods" -> "好物"
                "events" -> "活动与直播"
                "albums" -> "专辑与清单"
                else -> "二手市场"
            } + " · " + tabs.firstOrNull { it.first == tab }?.second.orEmpty()
        }
    }

    private fun askSearch() {
        val input = EditText(this).apply {
            hint = when (mode) {
                "digital" -> "搜索产品型号"
                "goods" -> "搜索好物"
                "albums" -> "搜索专辑"
                "secondhand" -> "搜索闲置"
                else -> "搜索活动"
            }
            setSingleLine()
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("搜索")
            .setView(input)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton("搜索") { _, _ ->
                query = input.text.toString().trim()
                parentId = ""
                parentTitle = ""
                if (mode == "digital") tab = "selector"
                updateTitle()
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
                    val seen = rows.map { it.id + it.title + it.url }.toSet()
                    rows + incoming.filter { it.id + it.title + it.url !in seen }
                }
                ended = incoming.isEmpty() || !reset && merged.size == rows.size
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
        if (parentId.isNotEmpty()) {
            return when (mode) {
                "digital" -> parseRows(
                    api.getDataListRaw(
                        parentId, parentTitle, "", lastItem.ifEmpty { null }, currentPage
                    ).awaitCall().string()
                )
                "goods" -> parseRows(api.getGoodsList("", parentId, currentPage).awaitCall().string())
                "albums" -> albumDetailRows(parentId)
                "secondhand" -> parseRows(
                    api.getSecondHandProductList(
                        parentId, "product", currentPage, "", lastItem
                    ).awaitCall().string()
                )
                else -> emptyList()
            }
        }
        if (query.isNotEmpty()) {
            return when (mode) {
                "digital" -> searchRows("product", query, currentPage)
                "goods" -> parseRows(api.searchGoods(keyword = query, page = currentPage).awaitCall().string())
                "albums" -> parseRows(api.searchAlbums(query, currentPage).awaitCall().string())
                "secondhand" -> searchRows("feed", "$query 二手", currentPage)
                else -> searchRows("feed", query, currentPage)
            }
        }
        return when (mode) {
            "digital" -> when (tab) {
                "brand" -> if (currentPage == 1) {
                    parseRows(api.getProductBrandList().awaitCall().string())
                } else emptyList()
                "category" -> if (currentPage == 1) {
                    parseRows(api.getProductCategoryList().awaitCall().string())
                } else emptyList()
                "compare" -> compareRows()
                else -> searchRows("product", "手机", currentPage)
            }
            "goods" -> when (tab) {
                "lists", "ranking" -> parseRows(api.getGoodsList("", "", currentPage).awaitCall().string())
                "store" -> if (PrefManager.isLogin) {
                    parseRows(api.getGoodsStoreItems(PrefManager.uid, currentPage).awaitCall().string())
                } else emptyList()
                "mine" -> if (PrefManager.isLogin) {
                    parseRows(
                        api.getDataListRaw(
                            "/goods/goodsFeedList?uid=${PrefManager.uid}",
                            "我的好物", "", lastItem.ifEmpty { null }, currentPage
                        ).awaitCall().string()
                    )
                } else emptyList()
                else -> parseRows(
                    api.getDataListRaw(
                        "V11_FIND_GOOD_GOODS_HOME", "好物", "", lastItem.ifEmpty { null }, currentPage
                    ).awaitCall().string()
                )
            }
            "events" -> if (tab == "live") {
                parseRows(
                    api.getDataListRaw(
                        "#/live/list", "直播", "", lastItem.ifEmpty { null }, currentPage
                    ).awaitCall().string()
                )
            } else {
                parseRows(api.getEventList(currentPage).awaitCall().string())
            }
            "albums" -> if (tab == "anylist") {
                if (PrefManager.isLogin) {
                    parseRows(api.getProductAlbums(PrefManager.uid, currentPage).awaitCall().string())
                } else emptyList()
            } else {
                parseRows(api.getAlbumList("recommend", currentPage).awaitCall().string())
            }
            else -> when (tab) {
                "brands" -> if (currentPage == 1) {
                    parseRows(api.getSecondHandBrandList().awaitCall().string())
                } else emptyList()
                "city" -> parseRows(
                    api.getDataListRaw(
                        "#/feed/ershouList?dataListType=staggered&city=同城", "同城闲置", null,
                        lastItem.ifEmpty { null }, currentPage,
                        pageContext = "{\"source\":\"c001apk-secondhand\"}"
                    ).awaitCall().string()
                )
                "mine" -> if (PrefManager.isLogin) {
                    searchRows("feed", PrefManager.username, currentPage)
                        .filter { it.raw.optString("feedType") == "ershou" }
                } else emptyList()
                else -> parseRows(
                    api.getDataListRaw(
                        "#/feed/ershouList?dataListType=staggered", "二手市场", null,
                        lastItem.ifEmpty { null }, currentPage,
                        pageContext = "{\"source\":\"c001apk-secondhand\"}"
                    ).awaitCall().string()
                )
            }
        }
    }

    private suspend fun searchRows(type: String, keyword: String, currentPage: Int): List<Row> {
        val response = api.getSearch(type, "all", "default", keyword, null, null, currentPage, null)
            .awaitCall()
        return response.data.orEmpty().map {
            Row(
                it.id.orEmpty(),
                it.title?.ifEmpty { it.message.orEmpty() } ?: it.message.orEmpty(),
                listOf(it.subTitle, it.username, it.feedType)
                    .filter { value -> !value.isNullOrEmpty() }.joinToString(" · "),
                it.logo?.ifEmpty { it.pic.orEmpty() } ?: it.pic.orEmpty(),
                it.url.orEmpty(),
                JSONObject().put("entityType", it.entityType).put("feedType", it.feedType.orEmpty())
            )
        }.filter { it.title.isNotEmpty() }
    }

    private suspend fun albumDetailRows(albumId: String): List<Row> {
        val root = JSONObject(api.getAlbumDetail(albumId).awaitCall().string())
        val data = root.optJSONObject("data") ?: return emptyList()
        val arrays = listOf("apkList", "apps", "entities", "list")
        for (key in arrays) {
            val array = data.optJSONArray(key)
            if (array != null && array.length() > 0) return parseArray(array)
        }
        return parseRows(root.toString())
    }

    private fun compareRows(): List<Row> {
        val values = getSharedPreferences("compare_products", Context.MODE_PRIVATE)
            .getStringSet("items", emptySet()).orEmpty()
        return values.mapNotNull { value ->
            val parts = value.split("|", limit = 3)
            if (parts.size < 2) null else Row(
                parts[0], parts[1], "长按移除对比", parts.getOrNull(2).orEmpty(), "", JSONObject()
            )
        }.sortedBy { it.title }
    }

    private fun parseRows(text: String): List<Row> {
        val root = JSONObject(text)
        val data = root.optJSONArray("data")
        if ((data == null || data.length() == 0) && root.optString("message").isNotEmpty()) {
            throw IllegalStateException(root.optString("message"))
        }
        if (data != null) return parseArray(data)
        val obj = root.optJSONObject("data") ?: return emptyList()
        for (key in listOf("list", "entities", "rows", "items")) {
            val array = obj.optJSONArray(key)
            if (array != null) return parseArray(array)
        }
        return parseArray(JSONArray().put(obj))
    }

    private fun parseArray(data: JSONArray): List<Row> {
        val out = mutableListOf<Row>()
        fun add(item: JSONObject) {
            val entities = item.optJSONArray("entities")
            val type = item.optString("entityType")
            if (entities != null && entities.length() > 0 &&
                type !in listOf("feed", "apk", "product", "album", "goods")
            ) {
                for (i in 0 until entities.length()) entities.optJSONObject(i)?.let(::add)
                if (item.optString("title").isEmpty()) return
            }
            val title = listOf(
                "title", "name", "message_title", "messageTitle", "productTitle",
                "goodsTitle", "albumTitle", "message"
            ).firstNotNullOfOrNull {
                item.optString(it).takeIf { value -> value.isNotEmpty() && value != "null" }
            }.orEmpty()
            if (title.isEmpty()) return
            val price = listOf("price", "ershou_price", "goodsPrice", "salePrice")
                .firstNotNullOfOrNull {
                    item.optString(it).takeIf { value -> value.isNotEmpty() && value != "0" }
                }.orEmpty()
            val sub = listOf(
                if (price.isEmpty()) "" else "¥$price",
                item.optString("subTitle"),
                item.optString("description"),
                item.optString("intro"),
                item.optString("city"),
                item.optString("username"),
                item.optString("developer"),
                item.optString("entityType")
            ).filter { it.isNotEmpty() && it != "null" }.distinct().joinToString(" · ")
            val icon = listOf("logo", "icon", "pic", "cover", "coverPic", "image", "goodsPic")
                .firstNotNullOfOrNull {
                    item.optString(it).takeIf { value -> value.isNotEmpty() && value != "null" }
                }.orEmpty()
            out.add(
                Row(
                    item.optString("id").ifEmpty { item.optString("entityId") }
                        .ifEmpty { item.optString("goodsId") },
                    title,
                    sub,
                    icon.substringBefore(","),
                    item.optString("url").ifEmpty { item.optString("link") }
                        .ifEmpty { item.optString("goodsUrl") },
                    item
                )
            )
        }
        for (i in 0 until data.length()) data.optJSONObject(i)?.let(::add)
        return out
    }

    private fun onRow(row: Row) {
        when {
            mode == "digital" && tab == "compare" -> showCompareDetail(row)
            mode == "digital" && parentId.isEmpty() && query.isEmpty() && tab != "selector" -> {
                parentId = row.url.ifEmpty { "#/product/productList?id=${row.id}" }
                parentTitle = row.title
                updateTitle()
                load(true)
            }
            mode == "digital" -> openProduct(row)
            mode == "goods" && tab in listOf("lists", "ranking") && parentId.isEmpty() && query.isEmpty() -> {
                parentId = row.id
                parentTitle = row.title
                updateTitle()
                load(true)
            }
            mode == "goods" -> {
                if (row.url.isNotEmpty()) NetWorkUtil.openLink(this, row.url, row.title)
                else showDetail(row)
            }
            mode == "events" && tab == "live" -> liveAction(row)
            mode == "events" -> showEvent(row)
            mode == "albums" && parentId.isEmpty() && tab == "albums" -> {
                parentId = row.id
                parentTitle = row.title
                updateTitle()
                load(true)
            }
            mode == "albums" && parentId.isNotEmpty() -> {
                val pkg = row.raw.optString("apkname").ifEmpty { row.raw.optString("packageName") }
                if (pkg.isNotEmpty()) {
                    IntentUtil.startActivity<AppActivity>(this) { putExtra("id", pkg) }
                } else showDetail(row)
            }
            mode == "albums" -> showDetail(row)
            mode == "secondhand" && tab == "brands" && parentId.isEmpty() -> {
                parentId = row.id
                parentTitle = row.title
                updateTitle()
                load(true)
            }
            mode == "secondhand" && parentId.isNotEmpty() -> {
                IntentUtil.startActivity<CarouselActivity>(this) {
                    putExtra("url", "#/feed/ershouList?dataListType=staggered&productId=${row.id}")
                    putExtra("title", row.title)
                }
            }
            row.id.isNotEmpty() && row.raw.optString("entityType") in listOf("feed", "") -> {
                IntentUtil.startActivity<FeedActivity>(this) { putExtra("id", row.id) }
            }
            row.url.isNotEmpty() -> NetWorkUtil.openLink(this, row.url, row.title)
            else -> showDetail(row)
        }
    }

    private fun onLongRow(row: Row) {
        when {
            mode == "digital" && tab == "compare" -> {
                val prefs = getSharedPreferences("compare_products", Context.MODE_PRIVATE)
                val values = prefs.getStringSet("items", emptySet()).orEmpty().toMutableSet()
                values.removeAll { it.startsWith(row.id + "|") }
                prefs.edit().putStringSet("items", values).apply()
                load(true)
            }
            mode == "digital" -> {
                val prefs = getSharedPreferences("compare_products", Context.MODE_PRIVATE)
                val values = prefs.getStringSet("items", emptySet()).orEmpty().toMutableSet()
                values.add("${row.id}|${row.title}|${row.icon}")
                prefs.edit().putStringSet("items", values).apply()
                makeToast("已加入产品对比")
            }
            mode == "secondhand" -> secondHandManage(row)
            else -> showDetail(row)
        }
    }

    private fun openProduct(row: Row) {
        IntentUtil.startActivity<TopicActivity>(this) {
            putExtra("type", "product")
            putExtra("title", row.title)
            putExtra("id", row.id)
        }
    }

    private fun showCompareDetail(row: Row) {
        lifecycleScope.launch {
            val text = runCatching {
                withContext(Dispatchers.IO) {
                    val root = JSONObject(api.getProductDetailRaw(row.id).awaitCall().string())
                    val data = root.optJSONObject("data") ?: JSONObject()
                    buildString {
                        append(data.optString("title").ifEmpty { row.title })
                        val configs = data.optJSONArray("configRows")
                        if (configs != null) {
                            for (i in 0 until configs.length()) {
                                val item = configs.optJSONObject(i) ?: continue
                                append("\n\n")
                                append(item.optString("title"))
                                append("\n")
                                append(item.optString("config_data"))
                            }
                        }
                        if (length == row.title.length) append("\n\n暂无参数")
                    }
                }
            }.getOrElse { it.message ?: "读取参数失败" }
            MaterialAlertDialogBuilder(this@MarketActivity)
                .setTitle(row.title)
                .setMessage(text)
                .setPositiveButton("打开产品页") { _, _ -> openProduct(row) }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }
    }

    private fun showDetail(row: Row) {
        MaterialAlertDialogBuilder(this)
            .setTitle(row.title)
            .setMessage(row.sub.ifEmpty { row.url.ifEmpty { "暂无详情" } })
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    private fun showEvent(row: Row) {
        lifecycleScope.launch {
            val text = runCatching {
                withContext(Dispatchers.IO) {
                    val data = JSONObject(api.getEventDetail(row.id).awaitCall().string())
                        .optJSONObject("data") ?: JSONObject()
                    listOf("description", "intro", "message", "content")
                        .firstNotNullOfOrNull {
                            data.optString(it).takeIf { value -> value.isNotEmpty() }
                        } ?: row.sub
                }
            }.getOrDefault(row.sub)
            MaterialAlertDialogBuilder(this@MarketActivity)
                .setTitle(row.title)
                .setMessage(text.ifEmpty { "暂无详情" })
                .setPositiveButton(android.R.string.ok, null)
                .show()
        }
    }

    private fun liveAction(row: Row) {
        MaterialAlertDialogBuilder(this)
            .setTitle(row.title)
            .setMessage(row.sub)
            .setNegativeButton("取消预约") { _, _ -> followLive(row, false) }
            .setPositiveButton("预约直播") { _, _ -> followLive(row, true) }
            .show()
    }

    private fun followLive(row: Row, follow: Boolean) {
        if (!PrefManager.isLogin) {
            makeToast("请先登录")
            return
        }
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    if (follow) api.followLive(row.id).awaitCall().string()
                    else api.unfollowLive(row.id).awaitCall().string()
                }
            }.onSuccess { makeToast(if (follow) "已预约" else "已取消预约") }
                .onFailure { makeToast(it.message ?: "操作失败") }
        }
    }

    private fun createAnyList() {
        if (!PrefManager.isLogin) {
            makeToast("请先登录")
            return
        }
        val title = input("清单标题")
        val description = input("清单描述")
        val items = input("条目名称，逗号分隔")
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(title)
            addView(description)
            addView(items)
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("新建 AnyList")
            .setView(root)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton("创建") { _, _ ->
                val names = items.text.toString().split(",", "，")
                    .map { it.trim() }.filter { it.isNotEmpty() }
                val form = HashMap<String, String>()
                form["title"] = title.text.toString().trim()
                form["description"] = description.text.toString().trim()
                form["album_type"] = "1"
                form["targetType"] = ""
                form["targetId"] = ""
                names.forEachIndexed { index, name ->
                    form["productItems[$index][id]"] = ""
                    form["productItems[$index][level]"] = "1"
                    form["productItems[$index][item_id]"] = ""
                    form["productItems[$index][item_logo]"] = ""
                    form["productItems[$index][item_name]"] = name
                    form["productItems[$index][item_description]"] = ""
                    form["productItems[$index][item_images]"] = ""
                    form["productItems[$index][display_order]"] = index.toString()
                }
                lifecycleScope.launch {
                    runCatching {
                        withContext(Dispatchers.IO) { api.createProductAlbum(form).awaitCall().string() }
                    }.onSuccess {
                        makeToast("清单已创建")
                        tab = "anylist"
                        load(true)
                    }.onFailure { makeToast(it.message ?: "创建失败") }
                }
            }
            .show()
    }

    private fun publishSecondHand() {
        if (!PrefManager.isLogin) {
            makeToast("请先登录")
            return
        }
        val fields = linkedMapOf(
            "title" to input("标题"),
            "message" to input("描述"),
            "price" to input("价格").apply { inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL },
            "link" to input("交易链接"),
            "city" to input("城市"),
            "province" to input("省份"),
            "pic" to input("商品图片链接（可空）"),
            "category" to input("分类 ID，默认 100").apply { setText("100") },
            "storeType" to input("商家填 1，个人填 2").apply { setText("2") },
            "dealType" to input("出售 0，收购 1，换机 2").apply { setText("0") },
            "productId" to input("")
        )
        listOf("category", "storeType", "dealType", "productId").forEach { key ->
            fields[key]?.visibility = android.view.View.GONE
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
            fields.values.forEach { addView(it) }
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("发布闲置")
            .setView(ScrollView(this).apply { addView(root) })
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton("发布") { _, _ ->
                val form = HashMap<String, String>()
                form["id"] = ""
                form["message"] = fields.getValue("message").text.toString().trim()
                form["type"] = "ershou"
                form["pic"] = fields.getValue("pic").text.toString().trim()
                form["status"] = "1"
                form["publish_status"] = "0"
                form["location"] = fields.getValue("city").text.toString().trim()
                form["latitude"] = "0.0"
                form["longitude"] = "0.0"
                form["message_title"] = fields.getValue("title").text.toString().trim()
                form["productId"] = fields.getValue("productId").text.toString().trim()
                form["location_city"] = fields.getValue("city").text.toString().trim()
                form["location_country"] = ""
                form["ershou_link"] = fields.getValue("link").text.toString().trim()
                form["ershou_price"] = fields.getValue("price").text.toString().trim()
                form["ershouTypeId"] = fields.getValue("category").text.toString().trim()
                form["store_type"] = fields.getValue("storeType").text.toString().trim().ifEmpty { "2" }
                form["ershou_deal_type"] = fields.getValue("dealType").text.toString().trim().ifEmpty { "0" }
                form["face_deal"] = "0"
                form["agree"] = "0"
                form["exchange_type"] = "0"
                form["ershou_config"] = ""
                form["province"] = fields.getValue("province").text.toString().trim()
                form["city_code"] = ""
                lifecycleScope.launch {
                    runCatching {
                        withContext(Dispatchers.IO) {
                            api.secondHandAgreement().awaitCall().string()
                            api.postCreateFeedRaw(form).awaitCall().string()
                        }
                    }.onSuccess { text ->
                        val root = runCatching { JSONObject(text) }.getOrNull()
                        if (root?.optJSONObject("data") != null) {
                            makeToast("闲置已发布")
                            load(true)
                        } else {
                            makeToast(root?.optString("message")?.ifEmpty { "发布失败" } ?: "发布失败")
                        }
                    }.onFailure { makeToast(it.message ?: "发布失败") }
                }
            }
            .show()
    }

    private fun secondHandManage(row: Row) {
        val actions = arrayOf("改价", "结束交易", "查看动态")
        MaterialAlertDialogBuilder(this)
            .setTitle(row.title)
            .setItems(actions) { _, which ->
                when (which) {
                    0 -> changePrice(row)
                    1 -> closeSecondHand(row)
                    else -> IntentUtil.startActivity<FeedActivity>(this) { putExtra("id", row.id) }
                }
            }
            .show()
    }

    private fun changePrice(row: Row) {
        val input = input("新价格").apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("改价")
            .setView(input)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton("确定") { _, _ ->
                val price = input.text.toString().trim()
                lifecycleScope.launch {
                    runCatching {
                        withContext(Dispatchers.IO) {
                            val detail = JSONObject(api.getFeedChangeDetail(row.id).awaitCall().string())
                                .optJSONObject("data") ?: error("读取原交易失败")
                            val form = HashMap<String, String>()
                            val keys = detail.keys()
                            while (keys.hasNext()) {
                                val key = keys.next()
                                val value = detail.opt(key)
                                if (value is String || value is Number || value is Boolean) {
                                    form[key] = value.toString()
                                }
                            }
                            form["id"] = row.id
                            form["type"] = "ershou"
                            form["message"] = detail.optString("message_raw_input")
                                .ifEmpty { detail.optString("message") }
                            form["pic"] = detail.optString("pic")
                            form["ershou_price"] = price
                            form["exchange_type"] = "0"
                            form["face_deal"] = "0"
                            api.postChangeFeed(form).awaitCall().string()
                        }
                    }.onSuccess {
                        makeToast("价格已更新")
                        load(true)
                    }.onFailure { makeToast(it.message ?: "改价失败") }
                }
            }
            .show()
    }

    private fun closeSecondHand(row: Row) {
        MaterialAlertDialogBuilder(this)
            .setTitle("结束交易")
            .setMessage(row.title)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton("结束") { _, _ ->
                lifecycleScope.launch {
                    runCatching {
                        withContext(Dispatchers.IO) {
                            api.changeSecondHandStatus(row.id, "-1").awaitCall().string()
                        }
                    }.onSuccess {
                        makeToast("交易已结束")
                        load(true)
                    }.onFailure { makeToast(it.message ?: "操作失败") }
                }
            }
            .show()
    }

    private fun input(hintText: String) = EditText(this).apply {
        hint = hintText
        setSingleLine(false)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
