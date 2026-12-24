package com.example.c001apk.ui.discover

import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.c001apk.logic.network.ApiService
import com.example.c001apk.logic.network.ApiServiceCreator
import com.example.c001apk.logic.network.ServiceType
import com.example.c001apk.ui.carousel.CarouselActivity
import com.example.c001apk.ui.market.MarketActivity
import com.example.c001apk.ui.publish.ContentManageActivity
import com.example.c001apk.ui.publish.PublishActivity
import com.example.c001apk.ui.collection.CollectionManageActivity
import com.example.c001apk.ui.collection.MyContentActivity
import com.example.c001apk.ui.account.AccountCenterActivity
import com.example.c001apk.ui.web.WebAccessActivity
import com.example.c001apk.util.IntentUtil
import com.example.c001apk.util.NetWorkUtil
import com.google.android.material.card.MaterialCardView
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

internal suspend fun <T> Call<T>.awaitCall(): T = suspendCancellableCoroutine { continuation ->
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

class DiscoverFragment : Fragment() {

    private data class Entry(val title: String, val sub: String, val action: () -> Unit)

    private lateinit var channelGrid: GridLayout
    private val api by lazy { ApiServiceCreator.create<ApiService>(ServiceType.API_SERVICE) }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val root = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(36), dp(20), dp(118))
        }
        root.addView(TextView(requireContext()).apply {
            text = "发现"
            textSize = 40f
            typeface = Typeface.DEFAULT_BOLD
        })
        root.addView(TextView(requireContext()).apply {
            text = "频道、专区与应用游戏"
            textSize = 15f
            alpha = 0.65f
            setPadding(0, dp(4), 0, dp(20))
        })
        root.addView(sectionTitle("内容专区"))
        root.addView(grid(
            listOf(
                Entry("头条精选", "编辑精选动态") { openPage("#/feed/digestList", "头条精选") },
                Entry("最新动态", "刚刚发布") { openPage("#/feed/newestList", "最新动态") },
                Entry("评测专区", "数码测评与体验") { openPage("#/board/数码测评", "评测专区") },
                Entry("点评广场", "产品与应用点评") { openPage("V16_RATINGSHOP", "点评广场") },
                Entry("话题广场", "服务端话题栏目") { openPage("V11_VERTICAL_TOPIC", "话题广场") },
                Entry("酷图精选", "摄影与壁纸") { openPage("V11_FIND_COOLPIC", "酷图精选") }
            )
        ))
        root.addView(sectionTitle("应用与游戏"))
        root.addView(grid(
            listOf(
                Entry("应用中心", "排行、分类与新品") { openCatalog("apps") },
                Entry("游戏中心", "排行、分类与游评") { openCatalog("games") },
                Entry("开发者作品", "按开发者查找应用") { askDeveloper() },
                Entry("游戏礼包", "领取与剩余数量") { openCatalog("gifts") }
            )
        ))
        root.addView(sectionTitle("数码与交易"))
        root.addView(grid(
            listOf(
                Entry("数码库", "品牌、分类、选机与对比") { openMarket("digital") },
                Entry("好物", "推荐、清单、好价榜") { openMarket("goods") },
                Entry("活动与直播", "活动详情与直播预约") { openMarket("events") },
                Entry("专辑与清单", "应用专辑与 AnyList") { openMarket("albums") },
                Entry("二手市场", "闲置、品牌型号与同城") { openMarket("secondhand") },
                Entry("酷回收", "型号回收估价") { openPage("#/erShou/recovery", "酷回收") }
            )
        ))
        root.addView(sectionTitle("发布与管理"))
        root.addView(grid(
            listOf(
                Entry("发布", "动态、图文、投票、提问") { openPublish("feed") },
                Entry("图文文章", "标题、正文与题图") { openPublish("article") },
                Entry("投票", "选项与投票时长") { openPublish("vote") },
                Entry("我的动态", "编辑、置顶与删除") { openManage("mine") },
                Entry("内容回收站", "被删与垃圾动态") { openManage("recycle") },
                Entry("隐藏的回复", "按动态读取与恢复") { openManage("hidden") }
            )
        ))
        root.addView(sectionTitle("收藏与我的内容"))
        root.addView(grid(
            listOf(
                Entry("收藏单管理", "新建、编辑、转移与导出") { openCollection() },
                Entry("我的专辑", "应用专辑") { openMyContent("albums") },
                Entry("我的投票", "我发布的投票") { openMyContent("votes") },
                Entry("我的礼包", "兑换码与记录") { openMyContent("gifts") },
                Entry("我的插件", "插件作品") { openMyContent("plugins") },
                Entry("我的看点号", "我管理的看点号") { openMyContent("dyh") },
                Entry("关注的问题", "问题关注") { openMyContent("questions") },
                Entry("关注的论坛", "数码吧关注") { openMyContent("forums") },
                Entry("关注的收藏单", "收藏单关注") { openMyContent("collections") },
                Entry("最近联系人", "最近私信联系人") { openMyContent("contacts") }
            )
        ))
        root.addView(sectionTitle("账号与设置"))
        root.addView(grid(
            listOf(
                Entry("账号中心", "Cookie 导入与官方授权") { openAccount("account") },
                Entry("通知中心", "通知与系统通知") { openAccount("notifications") },
                Entry("下载管理", "系统下载队列") { openAccount("downloads") },
                Entry("启动与快捷键", "启动页、侧边栏与快捷键") { openAccount("settings") },
                Entry("诊断日志", "查看、导出与清理缓存") { openAccount("diagnostics") },
                Entry("Web 访问", "本机或局域网只读访问") { openWeb() }
            )
        ))
        root.addView(sectionTitle("服务端发现频道"))
        channelGrid = grid(emptyList())
        root.addView(channelGrid)
        loadChannels()
        return ScrollView(requireContext()).apply {
            isFillViewport = true
            addView(root)
        }
    }

    private fun sectionTitle(text: String) = TextView(requireContext()).apply {
        this.text = text
        textSize = 20f
        typeface = Typeface.DEFAULT_BOLD
        setPadding(0, dp(18), 0, dp(10))
    }

    private fun grid(entries: List<Entry>) = GridLayout(requireContext()).apply {
        columnCount = 2
        entries.forEach { addView(card(it)) }
    }

    private fun card(entry: Entry): MaterialCardView {
        val content = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            addView(TextView(requireContext()).apply {
                text = entry.title
                textSize = 17f
                typeface = Typeface.DEFAULT_BOLD
                maxLines = 1
            })
            addView(TextView(requireContext()).apply {
                text = entry.sub
                textSize = 13f
                alpha = 0.65f
                maxLines = 1
                setPadding(0, dp(3), 0, 0)
            })
        }
        return MaterialCardView(requireContext()).apply {
            radius = dp(30).toFloat()
            cardElevation = 0f
            isClickable = true
            isFocusable = true
            addView(content)
            setOnClickListener { entry.action() }
            layoutParams = GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED, 1f),
                GridLayout.spec(GridLayout.UNDEFINED, 1f)
            ).apply {
                width = 0
                height = dp(92)
                setMargins(dp(4), dp(4), dp(4), dp(4))
            }
        }
    }

    private fun openPage(url: String, title: String) {
        if (url.startsWith("/t/")) {
            NetWorkUtil.openLink(requireContext(), url, title)
            return
        }
        IntentUtil.startActivity<CarouselActivity>(requireContext()) {
            putExtra("url", url)
            putExtra("title", title)
        }
    }

    private fun openWeb() {
        IntentUtil.startActivity<WebAccessActivity>(requireContext()) {}
    }

    private fun openAccount(tab: String) {
        IntentUtil.startActivity<AccountCenterActivity>(requireContext()) {
            putExtra("tab", tab)
        }
    }

    private fun openCollection() {
        IntentUtil.startActivity<CollectionManageActivity>(requireContext()) {}
    }

    private fun openMyContent(tab: String) {
        IntentUtil.startActivity<MyContentActivity>(requireContext()) {
            putExtra("tab", tab)
        }
    }

    private fun openPublish(type: String) {
        IntentUtil.startActivity<PublishActivity>(requireContext()) {
            putExtra("type", type)
        }
    }

    private fun openManage(mode: String) {
        IntentUtil.startActivity<ContentManageActivity>(requireContext()) {
            putExtra("mode", mode)
        }
    }

    private fun openMarket(mode: String) {
        IntentUtil.startActivity<MarketActivity>(requireContext()) {
            putExtra("mode", mode)
        }
    }

    private fun openCatalog(mode: String, developer: String = "") {
        IntentUtil.startActivity<CatalogActivity>(requireContext()) {
            putExtra("mode", mode)
            putExtra("developer", developer)
        }
    }

    private fun askDeveloper() {
        val input = EditText(requireContext()).apply {
            hint = "开发者名称"
            setSingleLine()
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("开发者作品")
            .setView(input)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton("查找") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty()) openCatalog("developer", name)
            }
            .show()
    }

    private fun loadChannels() {
        val fallback = listOf(
            "发现" to "#/feed/digestList",
            "最新" to "#/feed/newestList",
            "酷图" to "V11_FIND_COOLPIC",
            "应用" to "#/apk/list",
            "看看号" to "/user/dyhSubscribe"
        )
        showChannels(fallback)
        viewLifecycleOwner.lifecycleScope.launch {
            val channels = runCatching {
                withContext(Dispatchers.IO) {
                    parseChannels(JSONObject(api.getMainInit().awaitCall().string()))
                }
            }.getOrDefault(emptyList())
            if (channels.isNotEmpty() && isAdded) showChannels(channels)
        }
    }

    private fun showChannels(channels: List<Pair<String, String>>) {
        channelGrid.removeAllViews()
        channels.distinctBy { it.second }.take(30).forEach { (title, url) ->
            channelGrid.addView(card(Entry(title, "服务端频道") { openPage(url, title) }))
        }
    }

    private fun parseChannels(root: JSONObject): List<Pair<String, String>> {
        val data = root.optJSONArray("data") ?: return emptyList()
        val out = mutableListOf<Pair<String, String>>()
        for (i in 0 until data.length()) {
            val item = data.optJSONObject(i) ?: continue
            if (item.optString("id") == "20131" || item.optString("title") == "发现") {
                collectChannels(item, out)
            }
        }
        return out
    }

    private fun collectChannels(value: Any?, out: MutableList<Pair<String, String>>) {
        when (value) {
            is JSONObject -> {
                val type = value.optString("entityType").lowercase()
                val template = value.optString("entityTemplate").lowercase()
                val pageName = value.optString("pageName").ifEmpty { value.optString("page_name") }
                val extra = value.optJSONObject("extraDataArr")
                    ?: value.optJSONObject("extraData")
                    ?: JSONObject()
                val url = value.optString("url").ifEmpty { extra.optString("url") }
                    .ifEmpty { pageName }
                val title = value.optString("title")
                val visible = value.optString("page_visibility", "1") != "0" &&
                    value.optString("status", "1") != "0"
                if (visible && title.isNotEmpty() && url.isNotEmpty() &&
                    (type.contains("configpage") || template.contains("configpage") || pageName.isNotEmpty())
                ) {
                    out.add(title to url)
                }
                val keys = value.keys()
                while (keys.hasNext()) collectChannels(value.opt(keys.next()), out)
            }
            is JSONArray -> for (i in 0 until value.length()) collectChannels(value.opt(i), out)
            is String -> {
                val text = value.trim()
                if (text.startsWith("{")) {
                    collectChannels(runCatching { JSONObject(text) }.getOrNull(), out)
                } else if (text.startsWith("[")) {
                    collectChannels(runCatching { JSONArray(text) }.getOrNull(), out)
                }
            }
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
