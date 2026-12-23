package com.example.c001apk.ui.topic

import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.c001apk.adapter.FooterState
import com.example.c001apk.adapter.LoadingState
import com.example.c001apk.constant.Constants.LOADING_EMPTY
import com.example.c001apk.constant.Constants.LOADING_END
import com.example.c001apk.constant.Constants.LOADING_FAILED
import com.example.c001apk.logic.model.HomeFeedResponse
import com.example.c001apk.logic.repository.BlackListRepo
import com.example.c001apk.logic.repository.HistoryFavoriteRepo
import com.example.c001apk.logic.repository.NetworkRepo
import com.example.c001apk.ui.base.BaseAppViewModel
import com.example.c001apk.util.Event
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

class TopicContentViewModel @AssistedInject constructor(
    @Assisted("url") var url: String,
    @Assisted("title") var title: String,
    blackListRepo: BlackListRepo,
    historyRepo: HistoryFavoriteRepo,
    networkRepo: NetworkRepo
) : BaseAppViewModel(blackListRepo, historyRepo, networkRepo) {

    @AssistedFactory
    interface Factory {
        fun create(
            @Assisted("url") url: String,
            @Assisted("title") title: String,
        ): TopicContentViewModel
    }

    @Suppress("UNCHECKED_CAST")
    companion object {
        fun provideFactory(assistedFactory: Factory, url: String, title: String)
                : ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return assistedFactory.create(url, title) as T
            }
        }
    }

    val paramText = MutableLiveData<Event<String>>()

    private val isParamTab: Boolean =
        title.contains("参数") || url.contains("type=main")

    private val productIdFromUrl: String =
        url.substringAfter("id=", "").substringBefore("&").substringBefore("#")

    private var paramLoaded = false

    private val allowTypes: List<String> =
        if (isParamTab) listOf("feed", "topic", "product", "user", "card")
        else listOf("feed", "topic", "product", "user")

    override fun fetchData() {
        loadList()
    }

    private fun loadList() {
        viewModelScope.launch(Dispatchers.IO) {
            networkRepo.getDataList(url, title, "", lastItem, page)
                .onStart {
                    if (isLoadMore) {
                        if (listSize <= 0)
                            loadingState.postValue(LoadingState.Loading)
                        else
                            footerState.postValue(FooterState.Loading)
                    }
                }
                .collect { result ->
                    val dataListList = dataList.value?.toMutableList() ?: ArrayList()
                    val data = result.getOrNull()
                    if (data != null) {
                        if (!data.message.isNullOrEmpty()) {
                            if (listSize <= 0)
                                loadingState.postValue(LoadingState.LoadingError(data.message))
                            else
                                footerState.postValue(FooterState.LoadingError(data.message))
                        } else if (!data.data.isNullOrEmpty()) {
                            lastItem = data.data.last().id
                            if (isRefreshing)
                                dataListList.clear()
                            if (isRefreshing || isLoadMore) {
                                data.data.forEach {
                                    if (it.entityType in allowTypes)
                                        if (!blackListRepo.checkUid(it.userInfo?.uid.toString())
                                            && !blackListRepo.checkTopic(
                                                it.tags + it.ttitle + it.relationRows?.getOrNull(0)?.title
                                            )
                                        )
                                            dataListList.add(it)
                                }
                            }
                            page++
                            if (listSize <= 0) {
                                loadingState.postValue(LoadingState.LoadingDone)
                            } else
                                footerState.postValue(FooterState.LoadingDone)
                            dataList.postValue(dataListList)
                        } else if (data.data?.isEmpty() == true) {
                            isEnd = true
                            if (listSize <= 0)
                                loadingState.postValue(LoadingState.LoadingFailed(LOADING_EMPTY))
                            else {
                                if (isRefreshing)
                                    dataList.postValue(emptyList())
                                footerState.postValue(FooterState.LoadingEnd(LOADING_END))
                            }
                        }
                    } else {
                        isEnd = true
                        if (listSize <= 0)
                            loadingState.postValue(LoadingState.LoadingFailed(LOADING_FAILED))
                        else
                            footerState.postValue(FooterState.LoadingError(LOADING_FAILED))
                        result.exceptionOrNull()?.printStackTrace()
                    }
                    if (isParamTab && !paramLoaded) {
                        paramLoaded = true
                        val pid = productIdFromUrl.ifEmpty {
                            extractProductId(data?.data.orEmpty())
                        }
                        if (pid.isNotEmpty()) loadParamTable(pid)
                        else toastText.postValue(Event("参数页缺少产品 ID"))
                    }
                    isRefreshing = false
                    isLoadMore = false
                }
        }
    }

    private fun extractProductId(list: List<HomeFeedResponse.Data>): String {
        val regex = Regex("productId=(\\d+)")
        list.forEach { item ->
            listOf(item.url, item.extraUrl, item.message, item.entityId)
                .filterNotNull()
                .forEach { text ->
                    regex.find(text)?.let { return it.groupValues[1] }
                }
            item.entities?.forEach { child ->
                regex.find(child.url)?.let { return it.groupValues[1] }
            }
        }
        return ""
    }

    private fun loadParamTable(pid: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val response = networkRepo.getProductLayout(pid).first().getOrNull()
            if (response == null) {
                toastText.postValue(Event("产品详情加载失败(id=$pid)"))
                return@launch
            }
            if (!response.message.isNullOrEmpty()) {
                toastText.postValue(Event(response.message.orEmpty()))
                return@launch
            }
            val rows = response.data?.configRows.orEmpty()
            if (rows.isEmpty()) {
                toastText.postValue(Event("该产品暂无公开配置(id=$pid)"))
                return@launch
            }
            val entries = rows.map { row ->
                val raw = row.config_data?.takeIf { it.isNotBlank() } ?: row.id?.let { configId ->
                    val detail = networkRepo.getProductConfig(configId).first().getOrNull().orEmpty()
                    runCatching {
                        JSONObject(detail).optJSONObject("data")?.optString("config_data").orEmpty()
                    }.getOrDefault("")
                }.orEmpty()
                row to raw
            }
            val text = buildString {
                append("版本配置与参考价")
                entries.forEach { entry ->
                    val row = entry.first
                    append("\n\n· ").append(row.title.orEmpty().ifEmpty { "未命名配置" })
                    val price = row.price.orEmpty()
                    if (price.isNotBlank()) append("   ¥").append(price)
                    val meta = listOf(
                        row.release_time?.takeIf { it.isNotBlank() }?.let { "发布于 $it" }.orEmpty(),
                        row.cpu?.takeIf { it.isNotBlank() }?.let { "CPU $it" }.orEmpty(),
                        row.ram?.takeIf { it.isNotBlank() }?.let { "内存 $it" }.orEmpty()
                    ).filter { it.isNotEmpty() }
                    if (meta.isNotEmpty()) append("\n  ").append(meta.joinToString(" · "))
                    parseConfigData(entry.second).forEach { group ->
                        append("\n\n【").append(group.first).append("】")
                        group.second.forEach { field ->
                            append("\n").append(field.first).append("：").append(field.second)
                        }
                    }
                }
                val sections = dataList.value.orEmpty()
                if (sections.isNotEmpty()) {
                    append("\n\n———— 分区入口 ————")
                    sections.forEachIndexed { index, item ->
                        append("\n").append(index + 1).append(". [").append(item.entityType).append("] ")
                            .append(item.title.orEmpty())
                        append("\n   url=").append(item.url.orEmpty())
                        append("  id=").append(item.id.orEmpty())
                        append("  entityId=").append(item.entityId.orEmpty())
                        item.entities?.forEach { child ->
                            append("\n   - ").append(child.title).append("  ").append(child.url)
                        }
                    }
                }
            }
            if (text.isNotBlank()) paramText.postValue(Event(text))
        }
    }

    private fun parseConfigData(raw: String?): List<Pair<String, List<Pair<String, String>>>> {
        val groups = ArrayList<Pair<String, List<Pair<String, String>>>>()
        val json = raw?.takeIf { it.isNotBlank() } ?: return groups
        runCatching {
            val root = JSONObject(json)
            root.keys().forEach { group ->
                val obj = root.optJSONObject(group) ?: return@forEach
                val fields = ArrayList<Pair<String, String>>()
                obj.keys().forEach { key ->
                    val value = obj.opt(key)
                    val text = when (value) {
                        null, JSONObject.NULL -> ""
                        is JSONArray -> (0 until value.length()).mapNotNull { i ->
                            value.opt(i)?.toString()?.takeIf { it.isNotBlank() }
                        }.joinToString("，")
                        is JSONObject -> value.keys().asSequence().mapNotNull { k ->
                            value.opt(k)?.toString()?.takeIf { it.isNotBlank() }?.let { "$k: $it" }
                        }.joinToString("；")
                        else -> value.toString()
                    }
                    if (text.isNotBlank()) fields.add(key to text)
                }
                if (fields.isNotEmpty()) groups.add(group to fields)
            }
        }
        return groups
    }

}
