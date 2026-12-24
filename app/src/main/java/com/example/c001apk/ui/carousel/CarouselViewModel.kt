package com.example.c001apk.ui.carousel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.c001apk.adapter.FooterState
import com.example.c001apk.adapter.LoadingState
import com.example.c001apk.constant.Constants.LOADING_EMPTY
import com.example.c001apk.constant.Constants.LOADING_END
import com.example.c001apk.constant.Constants.LOADING_FAILED
import com.example.c001apk.logic.model.HomeFeedResponse
import com.example.c001apk.logic.model.TopicBean
import com.example.c001apk.logic.repository.BlackListRepo
import com.example.c001apk.logic.repository.HistoryFavoriteRepo
import com.example.c001apk.logic.repository.NetworkRepo
import com.example.c001apk.ui.base.BaseAppViewModel
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch

class CarouselViewModel @AssistedInject constructor(
    @Assisted("url") val url: String,
    @Assisted("title") val title: String,
    blackListRepo: BlackListRepo,
    historyRepo: HistoryFavoriteRepo,
    networkRepo: NetworkRepo
) : BaseAppViewModel(blackListRepo, historyRepo, networkRepo) {

    @AssistedFactory
    interface Factory {
        fun create(
            @Assisted("url") url: String,
            @Assisted("title") title: String
        ): CarouselViewModel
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

    var isAInit: Boolean = true
    var topicList: ArrayList<TopicBean>? = null
    var pageTitle: String? = null
    private var tmpList: ArrayList<HomeFeedResponse.Data>? = null

    private val feedId: String =
        url.substringAfter("id=", "").substringBefore("&").substringBefore("#")
    private val feedType: String =
        url.substringAfter("feedType=", "").substringBefore("&")
            .ifEmpty { url.substringAfter("type=", "feed").substringBefore("&") }
            .ifEmpty { "feed" }
    private val route: String = when {
        url.contains("dyhSubscribe") -> "dyh"
        url.contains("/feed/hotReplyList") -> "hotReply"
        url.contains("/feed/likeList") -> "likeUser"
        url.contains("/feed/forwardList") -> "forwardUser"
        else -> ""
    }
    private val interactionPath: String
        get() = when (route) {
            "hotReply" -> "/v6/feed/hotReplyList?discussMode=1"
            "likeUser" -> "/v6/feed/likeList?listType=lastupdate_desc"
            else -> "/v6/feed/forwardList?type=$feedType"
        }

    override fun fetchData() {
        loadCarouselList()
    }

    fun initCarouselList() {
        if (route.isNotEmpty() && route != "dyh") {
            loadInteractionList()
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val flow = if (route == "dyh") networkRepo.getDyhSubscribe(page)
            else networkRepo.getDataList(url, title, null, lastItem, page)
            flow.collect { result ->
                    val response = result.getOrNull()
                    if (response != null) {
                        if (!response.message.isNullOrEmpty() && response.data.isNullOrEmpty()) {
                            activityState.postValue(LoadingState.LoadingError(response.message))
                            return@collect
                        } else if (!response.data.isNullOrEmpty()) {
                            val isIconTabLinkGridCard =
                                response.data.find { it.entityTemplate == "iconTabLinkGridCard" }
                            if (isIconTabLinkGridCard != null) {
                                isIconTabLinkGridCard.entities?.map {
                                    TopicBean(it.url, it.title)
                                }?.let {
                                    topicList = ArrayList()
                                    topicList?.addAll(it)
                                }
                            } else {
                                tmpList = ArrayList()
                                lastItem = response.data.last().id
                                flatten(response.data).forEach {
                                    if (isRenderable(it))
                                        if (!blackListRepo.checkUid(it.userInfo?.uid.toString())
                                            && !blackListRepo.checkTopic(
                                                it.tags + it.ttitle + it.relationRows?.getOrNull(0)?.title
                                            )
                                        )
                                            tmpList?.add(it)
                                }
                            }

                            pageTitle = response.data.last().extraDataArr?.pageTitle
                            activityState.postValue(LoadingState.LoadingDone)
                        } else if (response.data?.isEmpty() == true) {
                            activityState.postValue(LoadingState.LoadingFailed(LOADING_EMPTY))
                        }
                    } else {
                        activityState.postValue(LoadingState.LoadingFailed(LOADING_FAILED))
                    }
                }
        }
    }

    private fun flatten(
        items: List<com.example.c001apk.logic.model.HomeFeedResponse.Data>
    ): List<com.example.c001apk.logic.model.HomeFeedResponse.Data> = items

    private fun isRenderable(item: com.example.c001apk.logic.model.HomeFeedResponse.Data): Boolean {
        if (item.entityType == "card") {
            return !item.entities.isNullOrEmpty() ||
                !item.title.isNullOrEmpty() || !item.message.isNullOrEmpty()
        }
        val type = item.entityType.orEmpty().lowercase()
        if (type.startsWith("feed") || type in listOf(
                "topic", "product", "user", "contacts", "apk", "collection",
                "noderating", "picture", "dyh", "article", "news", "goods",
                "album", "question", "answer", "vote", "live", "event"
            )
        ) return true
        return !item.message.isNullOrEmpty() || !item.title.isNullOrEmpty()
    }

    private fun loadCarouselList() {
        if (route.isNotEmpty() && route != "dyh") {
            loadInteractionList()
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            tmpList?.let {
                dataList.postValue(it)
                page++
                isRefreshing = false
                loadingState.postValue(LoadingState.LoadingDone)
                val onlyCards = tmpList?.all { it.entityType == "card" } == true
                tmpList = null
                if (onlyCards) {
                    isLoadMore = true
                    loadCarouselList()
                }
                return@launch
            }
            val flow = if (route == "dyh") networkRepo.getDyhSubscribe(page)
            else networkRepo.getDataList(url, title, "", lastItem, page)
            flow.onStart {
                    if (isLoadMore) {
                        if (listSize <= 0)
                            loadingState.postValue(LoadingState.Loading)
                        else
                            footerState.postValue(FooterState.Loading)
                    }
                }
                .collect { result ->
                    val topicDataList = dataList.value?.toMutableList() ?: ArrayList()
                    val data = result.getOrNull()
                    if (data != null) {
                        if (!data.message.isNullOrEmpty() && data.data.isNullOrEmpty()) {
                            if (listSize <= 0)
                                loadingState.postValue(LoadingState.LoadingError(data.message))
                            else
                                footerState.postValue(FooterState.LoadingError(data.message))
                            return@collect
                        } else if (!data.data.isNullOrEmpty()) {
                            lastItem = data.data.last().id
                            if (isRefreshing)
                                topicDataList.clear()
                            if (isRefreshing || isLoadMore) {
                                flatten(data.data).forEach {
                                    if (isRenderable(it))
                                        if (!blackListRepo.checkUid(it.userInfo?.uid.toString())
                                            && !blackListRepo.checkTopic(
                                                it.tags + it.ttitle + it.relationRows?.getOrNull(0)?.title
                                            )
                                        )
                                            topicDataList.add(it)
                                }
                            }
                            page++
                            if (listSize <= 0) {
                                loadingState.postValue(LoadingState.LoadingDone)
                            } else
                                footerState.postValue(FooterState.LoadingDone)
                            dataList.postValue(topicDataList)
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
                    isRefreshing = false
                    isLoadMore = false
                }
        }
    }

    private fun loadInteractionList() {
        viewModelScope.launch(Dispatchers.IO) {
            if (isRefreshing) page = 1
            val current = page
            networkRepo.getFeedUserList(interactionPath, feedId, current)
                .collect { result ->
                    val data = result.getOrNull()
                    val list = if (isRefreshing) ArrayList() else ArrayList(dataList.value.orEmpty())
                    if (data == null) {
                        isEnd = true
                        if (listSize <= 0) {
                            activityState.postValue(LoadingState.LoadingFailed(LOADING_FAILED))
                            loadingState.postValue(LoadingState.LoadingFailed(LOADING_FAILED))
                        } else {
                            footerState.postValue(FooterState.LoadingError(LOADING_FAILED))
                        }
                        result.exceptionOrNull()?.printStackTrace()
                    } else if (!data.message.isNullOrEmpty()) {
                        if (listSize <= 0) {
                            activityState.postValue(LoadingState.LoadingError(data.message.orEmpty()))
                            loadingState.postValue(LoadingState.LoadingError(data.message.orEmpty()))
                        } else {
                            footerState.postValue(FooterState.LoadingError(data.message.orEmpty()))
                        }
                    } else {
                        val rows = data.data.orEmpty().map { row ->
                            when (row.entityType) {
                                "user", "contacts", "feed_reply" -> row
                                else -> row.copy(
                                    entityType = if (route == "hotReply") "feed_reply" else "user"
                                )
                            }
                        }
                        list.addAll(rows)
                        if (rows.isNotEmpty()) page = current + 1 else isEnd = true
                        dataList.postValue(list)
                        if (listSize <= 0) {
                            val state =
                                if (rows.isEmpty()) LoadingState.LoadingFailed(LOADING_EMPTY)
                                else LoadingState.LoadingDone
                            activityState.postValue(state)
                            loadingState.postValue(state)
                        } else {
                            footerState.postValue(
                                if (isEnd) FooterState.LoadingEnd(LOADING_END)
                                else FooterState.LoadingDone
                            )
                        }
                    }
                    isRefreshing = false
                    isLoadMore = false
                }
        }
    }

}
