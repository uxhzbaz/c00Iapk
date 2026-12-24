package com.example.c001apk.logic.network

import com.example.c001apk.logic.model.ChatResponse
import com.example.c001apk.logic.model.CheckCountResponse
import com.example.c001apk.logic.model.CheckResponse
import com.example.c001apk.logic.model.CreateFeedResponse
import com.example.c001apk.logic.model.FeedContentResponse
import com.example.c001apk.logic.model.HitHistoryListResponse
import com.example.c001apk.logic.model.HomeFeedResponse
import com.example.c001apk.logic.model.LikeFeedResponse
import com.example.c001apk.logic.model.LikeReplyResponse
import com.example.c001apk.logic.model.LoadUrlResponse
import com.example.c001apk.logic.model.MessageResponse
import com.example.c001apk.logic.model.OSSUploadPrepareResponse
import com.example.c001apk.logic.model.PostReplyResponse
import com.example.c001apk.logic.model.TotalReplyResponse
import com.example.c001apk.logic.model.UpdateCheckResponse
import com.example.c001apk.logic.model.UserProfileResponse
import okhttp3.MultipartBody
import okhttp3.ResponseBody
import retrofit2.Call
import retrofit2.http.Field
import retrofit2.http.FieldMap
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Query
import retrofit2.http.Url


interface ApiService {

    @GET("/v6/main/indexV8")
    fun getHomeFeed(
        @Query("page") page: Int,
        @Query("firstLaunch") firstLaunch: Int,
        @Query("installTime") installTime: String,
        @Query("firstItem") firstItem: String?,
        @Query("lastItem") lastItem: String?,
        @Query("ids") ids: String = "",
    ): Call<HomeFeedResponse>

    @GET("/v6/feed/detail")
    fun getFeedContent(
        @Query("id") id: String,
        @Query("rid") rid: String?
    ): Call<FeedContentResponse>

    @GET("/v6/feed/replyList")
    fun getFeedContentReply(
        @Query("id") id: String,
        @Query("listType") listType: String,
        @Query("page") page: Int,
        @Query("firstItem") firstItem: String?,
        @Query("lastItem") lastItem: String?,
        @Query("discussMode") discussMode: Int,
        @Query("feedType") feedType: String,
        @Query("blockStatus") blockStatus: Int,
        @Query("fromFeedAuthor") fromFeedAuthor: Int
    ): Call<TotalReplyResponse>

    @GET("/v6/search")
    fun getSearch(
        @Query("type") type: String,
        @Query("feedType") feedType: String,
        @Query("sort") sort: String,
        @Query("searchValue") keyWord: String,
        @Query("pageType") pageType: String?,
        @Query("pageParam") pageParam: String?,
        @Query("page") page: Int,
        @Query("lastItem") lastItem: String?,
        @Query("showAnonymous") showAnonymous: Int = -1
    ): Call<HomeFeedResponse>

    @GET("/v6/feed/replyList?listType=&discussMode=0&feedType=feed_reply&blockStatus=0&fromFeedAuthor=0")
    fun getReply2Reply(
        @Query("id") id: String,
        @Query("page") page: Int,
        @Query("lastItem") lastItem: String?
    ): Call<TotalReplyResponse>

    @GET("/v6/user/space")
    fun getUserSpace(
        @Query("uid") uid: String,
    ): Call<UserProfileResponse>

    @GET("/v6/user/feedList?showAnonymous=0&isIncludeTop=1&showDoing=0")
    fun getUserFeed(
        @Query("uid") uid: String,
        @Query("page") page: Int,
        @Query("lastItem") lastItem: String?
    ): Call<HomeFeedResponse>

    /** 个人主页「图文」tab */
    @GET("/v6/user/htmlFeedList")
    fun getUserHtmlFeed(
        @Query("uid") uid: String,
        @Query("page") page: Int,
        @Query("lastItem") lastItem: String?
    ): Call<HomeFeedResponse>

    /** 个人主页「问答」tab */
    @GET("/v6/user/questionAndAnswerList")
    fun getUserQuestionAndAnswer(
        @Query("uid") uid: String,
        @Query("page") page: Int,
        @Query("lastItem") lastItem: String?
    ): Call<HomeFeedResponse>

    // ===== 云端浏览历史 =====

    /** 酷安云端浏览历史（打开详情接口时服务端自动记录，无需显式上报） */
    @GET("/v6/user/hitHistoryList")
    fun getHitHistoryList(
        @Query("page") page: Int,
        @Query("firstItem") firstItem: String?,
        @Query("lastItem") lastItem: String?,
    ): Call<HitHistoryListResponse>

    @GET("/v6/apk/detail")
    fun getAppInfo(
        @Query("id") id: String,
        @Query("installed") installed: Int = 1,
    ): Call<FeedContentResponse>

    @POST("/v6/apk/download?extra=")
    fun getAppDownloadLink(
        @Query("pn") id: String,
        @Query("aid") aid: String,
        @Query("vc") vc: String,
    ): Call<Any>

    @GET("/v6/livePhoto/showVideo")
    fun getLivePhotoVideo(
        @Query("picUrl") picUrl: String,
        @Query("id") id: String,
    ): Call<Any>

    @Multipart
    @POST("/v6/apk/checkUpdate?coolmarket_beta=0")
    fun getAppsUpdate(
        @Part pkgs: MultipartBody.Part
    ): Call<UpdateCheckResponse>

    @GET("/v6/topic/newTagDetail")
    fun getTopicLayout(
        @Query("tag") tag: String
    ): Call<FeedContentResponse>

    @GET("/v6/product/detail")
    fun getProductLayout(
        @Query("id") id: String
    ): Call<FeedContentResponse>

    @GET("/v6/user/profile")
    fun getProfile(
        @Query("uid") uid: String
    ): Call<UserProfileResponse>

    @GET
    fun getFollowList(
        @Url url: String,
        @Query("uid") uid: String,
        @Query("page") page: Int,
        @Query("lastItem") lastItem: String?
    ): Call<HomeFeedResponse>

    @POST
    fun postLikeFeed(
        @Url url: String,
        @Query("id") id: String
    ): Call<LikeFeedResponse>

    @POST
    fun postLikeReply(
        @Url url: String,
        @Query("id") id: String
    ): Call<LikeReplyResponse>

    @GET("/v6/account/checkLoginInfo")
    fun checkLoginInfo(
    ): Call<CheckResponse>

    @GET("/auth/login/")
    fun preGetLoginParam(
        @Query("type") type: String = "mobile"
    ): Call<ResponseBody>

    @GET("/auth/loginByCoolApk")
    fun getLoginParam(
    ): Call<ResponseBody>

    @POST("/auth/loginByCoolApk")
    @FormUrlEncoded
    fun tryLogin(@FieldMap data: HashMap<String, String?>): Call<ResponseBody>

    @GET
    fun getCaptcha(@Url url: String): Call<ResponseBody>

    @GET
    fun getValidateCaptcha(@Url url: String): Call<ResponseBody>

    @POST("v6/feed/reply")
    @FormUrlEncoded
    fun postReply(
        @FieldMap data: HashMap<String, String>,
        @Query("id") id: String,
        @Query("type") type: String
    ): Call<PostReplyResponse>

    @GET
    fun getFeedUserList(
        @Url path: String,
        @Query("id") id: String,
        @Query("page") page: Int,
    ): Call<HomeFeedResponse>

    @GET("/v6/product/config")
    fun getProductConfig(@Query("id") id: String): Call<ResponseBody>

    @GET("/v6/page/dataList")
    fun getDataList(
        @Query("url") url: String,
        @Query("title") title: String,
        @Query("subTitle") subTitle: String?,
        @Query("lastItem") lastItem: String?,
        @Query("page") page: Int
    ): Call<HomeFeedResponse>

    @GET("/v6/page/dataList")
    fun getDataListRaw(
        @Query("url") url: String,
        @Query("title") title: String,
        @Query("subTitle") subTitle: String?,
        @Query("lastItem") lastItem: String?,
        @Query("page") page: Int
    ): Call<ResponseBody>

    @GET("/v6/product/detail")
    fun getProductDetailRaw(@Query("id") id: String): Call<ResponseBody>

    @GET("/v6/product/getVersionList")
    fun getProductVersionListRaw(@Query("product_id") productId: String): Call<ResponseBody>

    @GET("/v6/dyhArticle/list")
    fun getDyhDetail(
        @Query("dyhId") dyhId: String,
        @Query("type") type: String,
        @Query("page") page: Int,
        @Query("lastItem") lastItem: String?
    ): Call<HomeFeedResponse>

    @GET("/auth/login")
    fun getSmsLoginParam(
        @Query("type") type: String = "mobile",
    ): Call<ResponseBody>

    @POST("/auth/login")
    @FormUrlEncoded
    fun getSmsToken(
        @Query("type") type: String = "mobile",
        @FieldMap data: HashMap<String, String?>
    ): Call<ResponseBody>

    @GET
    fun getMessage(
        @Url url: String,
        @Query("page") page: Int,
        @Query("lastItem") lastItem: String?
    ): Call<MessageResponse>

    @GET("/v6/message/chat")
    fun getChatMessage(
        @Query("ukey") ukey: String,
        @Query("page") page: Int,
        @Query("lastItem") lastItem: String?
    ): Call<ChatResponse>

    @GET("/v6/message/showImage")
    fun getImageUrl(
        @Query("id") id: String,
        @Query("type") type: String = "s"
    ): Call<Any>

    @POST("/v6/message/send")
    @FormUrlEncoded
    fun sendMessage(
        @FieldMap data: HashMap<String, String>,
        @Query("uid") uid: String
    ): Call<ChatResponse>

    @POST
    fun postFollowUnFollow(
        @Url url: String,
        @Query("uid") uid: String
    ): Call<LikeReplyResponse>

    @POST("/v6/feed/createFeed")
    @FormUrlEncoded
    fun postCreateFeed(
        @FieldMap data: HashMap<String, String>
    ): Call<CreateFeedResponse>

    @POST("/v6/account/requestValidate")
    @FormUrlEncoded
    fun postRequestValidate(
        @FieldMap data: HashMap<String, String?>
    ): Call<LikeReplyResponse>

    @GET("/v6/vote/commentList")
    fun getVoteComment(
        @Query("fid") fid: String,
        @Query("extra_key") extraKey: String,
        @Query("page") page: Int,
        @Query("firstItem") firstItem: String?,
        @Query("lastItem") lastItem: String?,
    ): Call<TotalReplyResponse>

    @GET("/v6/question/answerList")
    fun getAnswerList(
        @Query("id") fid: String,
        @Query("sort") sort: String,
        @Query("page") page: Int,
        @Query("firstItem") firstItem: String?,
        @Query("lastItem") lastItem: String?,
    ): Call<TotalReplyResponse>

    @GET("/v6/product/categoryList")
    fun getProductList(): Call<HomeFeedResponse>

    @GET
    fun getCollectionList(
        @Url url: String,
        @Query("uid") uid: String?,
        @Query("id") id: String?,
        @Query("showDefault") showDefault: Int,
        @Query("page") page: Int,
        @Query("lastItem") lastItem: String?
    ): Call<HomeFeedResponse>

    @GET("/v6/collection/list")
    fun getFeedCollectionOptions(
        @Query("uid") uid: String = "",
        @Query("id") id: String,
        @Query("type") type: String = "feed",
        @Query("showDefault") showDefault: Int = 1,
        @Query("page") page: Int = 1,
        @Query("firstItem") firstItem: String = "",
        @Query("lastItem") lastItem: String = ""
    ): Call<HomeFeedResponse>

    @POST("/v6/collection/addItem")
    @FormUrlEncoded
    fun updateCollectionItem(
        @Field("id") id: String,
        @Field("cancelId") cancelId: String,
        @Field("targetId") targetId: String,
        @Field("type") type: String = "feed",
        @Field("trace") trace: String = ""
    ): Call<LikeReplyResponse>

    @GET("/v6/account/loadConfig")
    fun getLoadConfig(
        @Query("key") key: String = "my_page_card_config",
        @Query("refresh") refresh: Int = 0
    ): Call<ResponseBody>

    @GET("/v6/erShou/configList")
    fun getSecondHandConfigs(
        @Query("productId") productId: String
    ): Call<ResponseBody>

    @GET("/v6/erShou/getRecoveryPrice")
    fun getRecoveryPrice(
        @Query("configId") configId: String
    ): Call<ResponseBody>

    @POST
    fun postDelete(
        @Url url: String,
        @Query("id") id: String,
    ): Call<LikeReplyResponse>

    @POST("/v6/product/changeFollowStatus")
    @FormUrlEncoded
    fun postFollow(
        @FieldMap data: HashMap<String, String>
    ): Call<LikeReplyResponse>

    @GET
    fun getFollow(
        @Url url: String,
        @Query("tag") tag: String?,
        @Query("id") id: String?,
    ): Call<LikeFeedResponse>

    @POST("/v6/upload/ossUploadPrepare")
    @FormUrlEncoded
    fun postOSSUploadPrepare(
        @FieldMap data: HashMap<String, String>
    ): Call<OSSUploadPrepareResponse>

    @GET("/v6/feed/searchTag")
    fun getSearchTag(
        @Query("q") query: String,
        @Query("page") page: Int,
        @Query("recentIds") recentIds: String?,
        @Query("firstItem") firstItem: String?,
        @Query("lastItem") lastItem: String?,
    ): Call<HomeFeedResponse>

    @GET("/v6/feed/loadShareUrl")
    fun loadShareUrl(
        @Query("url") url: String,
        @Query("packageName") packageName: String = "",
    ): Call<LoadUrlResponse>

    @GET("/v6/notification/checkCount")
    fun checkCount(): Call<CheckCountResponse>
    
    @GET("/v6/feed/changeHistoryList")
    fun getChangeHistory(@Query("id") id: String): Call<ResponseBody>
    @GET("/v6/feed/replyDetail")
    fun getReplyDetail(@Query("id") id: String): Call<ResponseBody>

}