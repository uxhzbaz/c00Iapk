package com.example.c001apk.logic.repository

import com.example.c001apk.di.AccountService
import com.example.c001apk.di.Api1Service
import com.example.c001apk.di.Api1ServiceNoRedirect
import com.example.c001apk.di.Api2Service
import com.example.c001apk.logic.network.ApiService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.MultipartBody
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

@Singleton
class NetworkRepo @Inject constructor(
    @Api1Service
    private val apiService: ApiService,
    @Api1ServiceNoRedirect
    private val apiServiceNoRedirect: ApiService,
    @Api2Service
    private val api2Service: ApiService,
    @AccountService
    private val accountService: ApiService,
) {

    suspend fun getHomeFeed(
        page: Int,
        firstLaunch: Int,
        installTime: String,
        firstItem: String?,
        lastItem: String?
    ) = fire {
        Result.success(
            api2Service.getHomeFeed(page, firstLaunch, installTime, firstItem, lastItem).await()
        )
    }

    suspend fun getFeedContent(id: String, rid: String?) = fire {
        Result.success(api2Service.getFeedContent(id, rid).await())
    }

    suspend fun getChangeHistory(id: String) = fire {
    Result.success(api2Service.getChangeHistory(id).await().string())
    }
    suspend fun getReplyDetail(id: String) = fire {
    Result.success(api2Service.getReplyDetail(id).await().string())
    }

    suspend fun getFeedContentReply(
        id: String,
        listType: String,
        page: Int,
        firstItem: String?,
        lastItem: String?,
        discussMode: Int,
        feedType: String,
        blockStatus: Int,
        fromFeedAuthor: Int
    ) = fire {
        Result.success(
            api2Service.getFeedContentReply(
                id,
                listType,
                page,
                firstItem,
                lastItem,
                discussMode,
                feedType,
                blockStatus,
                fromFeedAuthor
            ).await()
        )
    }

    suspend fun getSearch(
        type: String, feedType: String, sort: String, keyWord: String, pageType: String?,
        pageParam: String?, page: Int, lastItem: String?
    ) = fire {
        Result.success(
            apiService.getSearch(
                type, feedType, sort, keyWord, pageType, pageParam, page, lastItem
            ).await()
        )
    }

    suspend fun getReply2Reply(id: String, page: Int, lastItem: String?) = fire {
        Result.success(apiService.getReply2Reply(id, page, lastItem).await())
    }

    suspend fun getTopicLayout(tag: String) = fire {
        Result.success(api2Service.getTopicLayout(tag).await())
    }

    suspend fun getProductLayout(id: String) = fire {
        Result.success(apiService.getProductLayout(id).await())
    }

    suspend fun getUserSpace(uid: String) = fire {
        Result.success(apiService.getUserSpace(uid).await())
    }

    suspend fun getUserFeed(uid: String, page: Int, lastItem: String?) = fire {
        Result.success(apiService.getUserFeed(uid, page, lastItem).await())
    }

    suspend fun getUserHtmlFeed(uid: String, page: Int, lastItem: String?) = fire {
        Result.success(apiService.getUserHtmlFeed(uid, page, lastItem).await())
    }

    suspend fun getUserQuestionAndAnswer(uid: String, page: Int, lastItem: String?) = fire {
        Result.success(apiService.getUserQuestionAndAnswer(uid, page, lastItem).await())
    }

    suspend fun getHitHistoryList(page: Int, firstItem: String?, lastItem: String?) = fire {
        Result.success(apiService.getHitHistoryList(page, firstItem, lastItem).await())
    }

    suspend fun getAppInfo(id: String) = fire {
        Result.success(apiService.getAppInfo(id).await())
    }

    suspend fun getAppDownloadLink(pn: String, aid: String, vc: String) = fire {
        val appResponse = apiServiceNoRedirect.getAppDownloadLink(pn, aid, vc).response()
        Result.success(appResponse.headers()["Location"])
    }

    suspend fun getLivePhotoVideoUrl(picUrl: String, id: String): String? =
        runCatching {
            apiServiceNoRedirect.getLivePhotoVideo(picUrl, id).response().headers()["Location"]
        }.getOrNull()

    suspend fun getAppsUpdate(pkgs: String) = fire {
        val multipartBody =
            MultipartBody.Part.createFormData("pkgs", pkgs)
        val appResponse = apiService.getAppsUpdate(multipartBody).await()
        Result.success(appResponse.data)
    }

    suspend fun getProfile(uid: String) = fire {
        Result.success(api2Service.getProfile(uid).await())
    }

    suspend fun getFollowList(url: String, uid: String, page: Int, lastItem: String?) = fire {
        Result.success(apiService.getFollowList(url, uid, page, lastItem).await())
    }

    suspend fun postLikeFeed(url: String, id: String) = fire {
        Result.success(apiService.postLikeFeed(url, id).await())
    }

    suspend fun postLikeReply(url: String, id: String) = fire {
        Result.success(apiService.postLikeReply(url, id).await())
    }

    suspend fun checkLoginInfo() = fire {
        Result.success(apiService.checkLoginInfo().response())
    }

    suspend fun preGetLoginParam() = fire {
        Result.success(accountService.preGetLoginParam().response())
    }

    suspend fun getLoginParam() = fire {
        Result.success(accountService.getLoginParam().response())
    }

    suspend fun tryLogin(data: HashMap<String, String?>) = fire {
        Result.success(accountService.tryLogin(data).response())
    }

    suspend fun getCaptcha(url: String) = fire {
        Result.success(accountService.getCaptcha(url).response())
    }

    suspend fun getValidateCaptcha(url: String) = fire {
        Result.success(apiService.getValidateCaptcha(url).response())
    }

    suspend fun postReply(data: HashMap<String, String>, id: String, type: String) = fire {
        Result.success(apiService.postReply(data, id, type).await())
    }

    suspend fun getFeedUserList(path: String, id: String, page: Int) = fire {
        Result.success(apiService.getFeedUserList(path, id, page).await())
    }

    suspend fun getProductConfig(id: String) = fire {
        Result.success(apiService.getProductConfig(id).await().string())
    }

    suspend fun getDataListRaw(
        url: String, title: String, subTitle: String?, lastItem: String?, page: Int
    ) = fire {
        Result.success(
            apiService.getDataListRaw(
                url, title.ifEmpty { null }, subTitle?.ifEmpty { null },
                lastItem?.ifEmpty { null }, page,
                pageContext = "{\"source\":\"c001apk\"}"
            ).await().string()
        )
    }

    suspend fun getDyhSubscribe(page: Int) = fire {
        Result.success(apiService.getDyhSubscribe(page).await())
    }

    suspend fun getProductDetailRaw(id: String) = fire {
        Result.success(apiService.getProductDetailRaw(id).await().string())
    }

    suspend fun getProductVersionListRaw(id: String) = fire {
        Result.success(apiService.getProductVersionListRaw(id).await().string())
    }

    suspend fun getDataList(
        url: String, title: String, subTitle: String?, lastItem: String?, page: Int
    ) = fire {
        Result.success(
            apiService.getDataList(
                url, title.ifEmpty { null }, subTitle?.ifEmpty { null },
                lastItem?.ifEmpty { null }, page,
                pageContext = "{\"source\":\"c001apk\"}"
            ).await()
        )
    }

    suspend fun getDyhDetail(dyhId: String, type: String, page: Int, lastItem: String?) =
        fire {
            Result.success(apiService.getDyhDetail(dyhId, type, page, lastItem).await())
        }

    suspend fun getMessage(url: String, page: Int, lastItem: String?) = fire {
        Result.success(apiService.getMessage(url, page, lastItem).await())
    }

    suspend fun getChatMessage(ukey: String, page: Int, lastItem: String?) = fire {
        Result.success(apiService.getChatMessage(ukey, page, lastItem).await())
    }

    suspend fun getImageUrl(id: String) = fire {
        val response = apiServiceNoRedirect.getImageUrl(id).response()
        Result.success(response.headers()["Location"])
    }

    suspend fun sendMessage(data: HashMap<String, String>, uid: String) = fire {
        Result.success(apiService.sendMessage(data, uid).await())
    }

    suspend fun postFollowUnFollow(url: String, uid: String) = fire {
        Result.success(apiService.postFollowUnFollow(url, uid).await())
    }

    suspend fun postCreateFeed(data: HashMap<String, String>) = fire {
        Result.success(apiService.postCreateFeed(data).await())
    }

    suspend fun postRequestValidate(data: HashMap<String, String?>) = fire {
        Result.success(apiService.postRequestValidate(data).await())
    }

    suspend fun getVoteComment(
        fid: String,
        extraKey: String,
        page: Int,
        firstItem: String?,
        lastItem: String?,
    ) = fire {
        Result.success(apiService.getVoteComment(fid, extraKey, page, firstItem, lastItem).await())
    }

    suspend fun getAnswerList(
        id: String,
        sort: String,
        page: Int,
        firstItem: String?,
        lastItem: String?,
    ) = fire {
        Result.success(apiService.getAnswerList(id, sort, page, firstItem, lastItem).await())
    }

    suspend fun getProductList() = fire {
        Result.success(apiService.getProductList().await())
    }

    suspend fun getCollectionList(
        url: String,
        uid: String?,
        id: String?,
        showDefault: Int,
        page: Int,
        lastItem: String?
    ) = fire {
        Result.success(
            apiService.getCollectionList(url, uid, id, showDefault, page, lastItem).await()
        )
    }

    suspend fun getFeedCollectionOptions(id: String) = fire {
        Result.success(apiService.getFeedCollectionOptions(id = id).await())
    }

    suspend fun updateCollectionItem(
        id: String,
        cancelId: String,
        targetId: String
    ) = fire {
        Result.success(apiService.updateCollectionItem(id, cancelId, targetId).await())
    }

    suspend fun deleteChatMessage(ukey: String, id: String) = fire {
        Result.success(apiService.deleteChatMessage(ukey, id).await())
    }

    suspend fun postDelete(url: String, id: String) = fire {
        Result.success(apiService.postDelete(url, id).await())
    }

    suspend fun postFollow(data: HashMap<String, String>) = fire {
        Result.success(apiService.postFollow(data).await())
    }

    suspend fun getFollow(url: String, tag: String?, id: String?) = fire {
        Result.success(apiService.getFollow(url, tag, id).await())
    }

    suspend fun postOSSUploadPrepare(data: HashMap<String, String>) = fire {
        Result.success(apiService.postOSSUploadPrepare(data).await())
    }

    suspend fun getSearchTag(
        query: String,
        page: Int,
        recentIds: String?,
        firstItem: String?,
        lastItem: String?,
    ) = fire {
        Result.success(apiService.getSearchTag(query, page, recentIds, firstItem, lastItem).await())
    }

    suspend fun loadShareUrl(url: String) = fire {
        Result.success(apiService.loadShareUrl(url).await())
    }

    suspend fun checkCount() = fire {
        Result.success(apiService.checkCount().await())
    }

    private suspend fun <T> Call<T>.await(): T {
        return suspendCoroutine { continuation ->
            enqueue(object : Callback<T> {
                override fun onResponse(call: Call<T>, response: Response<T>) {
                    if (response.isSuccessful) {
                        response.body()?.let { continuation.resume(it) }
                            ?: continuation.resumeWithException(
                                RuntimeException("empty body, code=${response.code()}")
                            )
                    } else {
                        val err = response.errorBody()?.string()
                        continuation.resumeWithException(
                            RuntimeException("http ${response.code()} ${response.message()}: $err")
                        )
                    }
                }

                override fun onFailure(call: Call<T>, t: Throwable) {
                    continuation.resumeWithException(t)
                }
            })
        }
    }

    private suspend fun <T> Call<T>.response(): Response<T> {
        return suspendCoroutine { continuation ->
            enqueue(object : Callback<T> {
                override fun onResponse(call: Call<T>, response: Response<T>) {
                    continuation.resume(response)
                }

                override fun onFailure(call: Call<T>, t: Throwable) {
                    continuation.resumeWithException(t)
                }
            })
        }
    }

    private fun <T> fire(block: suspend () -> Result<T>) =
        flow {
            val result = try {
                block()
            } catch (e: Exception) {
                Result.failure(e)
            }
            emit(result)
        }.flowOn(Dispatchers.IO)

}
