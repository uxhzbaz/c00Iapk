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

    @GET("/v6/main/init")
    fun getMainInit(): Call<ResponseBody>

    @GET("/v6/apk/realRankList")
    fun getApkRankList(
        @Query("apkType") apkType: String,
        @Query("page") page: Int,
        @Query("lastItem") lastItem: String?
    ): Call<ResponseBody>

    @GET("/v6/apk/categoryList")
    fun getApkCategories(@Query("apkType") apkType: String): Call<ResponseBody>

    @GET("/v6/apk/index")
    fun getApkCategoryIndex(
        @Query("apkType") apkType: String,
        @Query("rankType") rankType: String,
        @Query("page") page: Int,
        @Query("lastItem") lastItem: String?,
        @Query("listType") listType: String = "cat",
        @Query("catId") catId: String
    ): Call<ResponseBody>

    @GET("/v6/apk/search")
    fun getApkCategoryTag(
        @Query("apkType") apkType: String,
        @Query("rankType") rankType: String,
        @Query("page") page: Int,
        @Query("lastItem") lastItem: String?,
        @Query("searchType") searchType: String = "tag",
        @Query("tag") tag: String
    ): Call<ResponseBody>

    @GET("/v6/apk/search")
    fun searchApksByDeveloper(
        @Query("searchType") searchType: String = "developer",
        @Query("developer") developer: String,
        @Query("page") page: Int,
        @Query("lastItem") lastItem: String?
    ): Call<ResponseBody>

    @GET("/v6/apk/giftList")
    fun getApkGiftList(
        @Query("page") page: Int,
        @Query("firstItem") firstItem: String? = null,
        @Query("lastItem") lastItem: String? = null
    ): Call<ResponseBody>

    @GET("/v6/user/dyhSubscribe")
    fun getDyhSubscribe(@Query("page") page: Int): Call<HomeFeedResponse>

    @GET("/v6/goods/goodsStoreItemList")
    fun getGoodsStoreItems(
        @Query("uid") uid: String,
        @Query("page") page: Int
    ): Call<ResponseBody>

    @GET("/v6/apk/getGift")
    fun claimApkGift(@Query("docId") docId: String): Call<ResponseBody>

    @GET("/v6/product/brandList")
    fun getProductBrandList(): Call<ResponseBody>

    @GET("/v6/product/categoryList")
    fun getProductCategoryList(): Call<ResponseBody>

    @GET("/v6/goods/search")
    fun searchGoods(
        @Query("keyword") keyword: String,
        @Query("sortName") sortName: String = "",
        @Query("sort") sort: String = "",
        @Query("isCoupon") isCoupon: Int = 0,
        @Query("page") page: Int
    ): Call<ResponseBody>

    @GET("/v6/goodsList/list")
    fun getGoodsList(
        @Query("uid") uid: String,
        @Query("goodsId") goodsId: String,
        @Query("page") page: Int
    ): Call<ResponseBody>

    @GET("/v6/event/list")
    fun getEventList(@Query("page") page: Int): Call<ResponseBody>

    @GET("/v6/event/detail")
    fun getEventDetail(@Query("id") id: String): Call<ResponseBody>

    @GET("/v6/live/follow")
    fun followLive(@Query("id") id: String): Call<ResponseBody>

    @GET("/v6/live/unFollow")
    fun unfollowLive(@Query("id") id: String): Call<ResponseBody>

    @GET("/v6/album/list")
    fun getAlbumList(
        @Query("listType") listType: String,
        @Query("page") page: Int
    ): Call<ResponseBody>

    @GET("/v6/album/search")
    fun searchAlbums(
        @Query("q") query: String,
        @Query("page") page: Int
    ): Call<ResponseBody>

    @GET("/v6/album/detail")
    fun getAlbumDetail(@Query("id") id: String): Call<ResponseBody>

    @GET("/v6/user/productAlbumList")
    fun getProductAlbums(
        @Query("uid") uid: String,
        @Query("page") page: Int
    ): Call<ResponseBody>

    @POST("/v6/productAlbum/create")
    @FormUrlEncoded
    fun createProductAlbum(@FieldMap data: HashMap<String, String>): Call<ResponseBody>

    @GET("/v6/erShou/brandList")
    fun getSecondHandBrandList(): Call<ResponseBody>

    @GET("/v6/erShou/productList")
    fun getSecondHandProductList(
        @Query("id") id: String,
        @Query("listType") listType: String,
        @Query("page") page: Int,
        @Query("firstItem") firstItem: String,
        @Query("lastItem") lastItem: String
    ): Call<ResponseBody>

    @GET("/v6/erShou/agreement")
    fun secondHandAgreement(@Query("action") action: String = ""): Call<ResponseBody>

    @POST("/v6/erShou/changeStatus")
    @FormUrlEncoded
    fun changeSecondHandStatus(
        @Field("id") id: String,
        @Field("status") status: String
    ): Call<ResponseBody>

    @POST("/v6/feed/createFeed")
    @FormUrlEncoded
    fun postCreateFeedRaw(@FieldMap data: HashMap<String, String>): Call<ResponseBody>

    @GET("/v6/feed/changeDetail")
    fun getFeedChangeDetail(
        @Query("id") id: String,
        @Query("rid") rid: String = "",
        @Query("noticeId") noticeId: String = "",
        @Query("fromApi") fromApi: String = ""
    ): Call<ResponseBody>

    @POST("/v6/feed/changeFeed")
    @FormUrlEncoded
    fun postChangeFeed(@FieldMap data: HashMap<String, String>): Call<ResponseBody>

    @POST("/v6/feed/deleteFeed")
    fun deleteFeed(@Query("id") id: String): Call<ResponseBody>

    @POST("/v6/feed/deleteReply")
    fun deleteReply(@Query("id") id: String): Call<ResponseBody>

    @POST("/v6/feed/addTopToNode")
    @FormUrlEncoded
    fun addTopToNode(
        @Field("nodeType") nodeType: String,
        @Field("nodeId") nodeId: String,
        @Field("feedId") feedId: String
    ): Call<ResponseBody>

    @POST("/v6/feed/cancelTopFromNode")
    @FormUrlEncoded
    fun cancelTopFromNode(
        @Field("nodeType") nodeType: String,
        @Field("nodeId") nodeId: String,
        @Field("feedId") feedId: String
    ): Call<ResponseBody>

    @GET("/v6/feed/spamFeedList")
    fun getSpamFeedList(
        @Query("type") type: String = "feed",
        @Query("channel") channel: String = "feed",
        @Query("spamType") spamType: String = "feed",
        @Query("subType") subType: String = "feed",
        @Query("page") page: Int
    ): Call<ResponseBody>

    @GET("/v6/feed/replyList")
    fun getHiddenReplies(
        @Query("id") id: String,
        @Query("listType") listType: String = "",
        @Query("page") page: Int,
        @Query("discussMode") discussMode: Int = 0,
        @Query("feedType") feedType: String = "feed_reply",
        @Query("blockStatus") blockStatus: Int = 4,
        @Query("fromFeedAuthor") fromFeedAuthor: Int = 0
    ): Call<ResponseBody>

    @POST("/v6/feed/hideReply")
    fun hideReply(@Query("id") id: String): Call<ResponseBody>

    @POST("/v6/feed/resumeHideReply")
    fun resumeHideReply(@Query("id") id: String): Call<ResponseBody>

    @GET("/v6/collection/list")
    fun getCollectionList(
        @Query("uid") uid: String,
        @Query("showDefault") showDefault: Int = 1,
        @Query("page") page: Int,
        @Query("firstItem") firstItem: String,
        @Query("lastItem") lastItem: String
    ): Call<ResponseBody>

    @GET("/v6/collection/itemlist")
    fun getCollectionItems(
        @Query("id") id: String,
        @Query("page") page: Int,
        @Query("firstItem") firstItem: String,
        @Query("lastItem") lastItem: String,
        @Query("listType") listType: String = "allFeedType"
    ): Call<ResponseBody>

    @POST("/v6/collection/create")
    @FormUrlEncoded
    fun createCollection(
        @Field("title") title: String,
        @Field("description") description: String,
        @Field("pic") pic: String,
        @Field("isOpen") isOpen: Int,
        @Field("sourceId") sourceId: String = ""
    ): Call<ResponseBody>

    @POST("/v6/collection/update")
    @FormUrlEncoded
    fun updateCollection(
        @Field("id") id: String,
        @Field("title") title: String,
        @Field("description") description: String,
        @Field("pic") pic: String,
        @Field("isOpen") isOpen: Int
    ): Call<ResponseBody>

    @POST("/v6/collection/delete")
    @FormUrlEncoded
    fun deleteCollection(@Field("id") id: String): Call<ResponseBody>

    @POST("/v6/collection/removeItem")
    @FormUrlEncoded
    fun removeCollectionItem(@Field("itemId") itemId: String): Call<ResponseBody>

    @POST("/v6/collection/topItem")
    @FormUrlEncoded
    fun topCollectionItem(
        @Field("itemId") itemId: String,
        @Field("top") top: Int
    ): Call<ResponseBody>

    @POST("/v6/collection/removeUnUseItem")
    @FormUrlEncoded
    fun clearCollectionInvalid(@Field("colId") colId: String): Call<ResponseBody>

    @GET("/v6/collection/follow")
    fun followCollection(@Query("id") id: String): Call<ResponseBody>

    @GET("/v6/collection/unFollow")
    fun unfollowCollection(@Query("id") id: String): Call<ResponseBody>

    @GET("/v6/user/albumList")
    fun getUserAlbums(
        @Query("uid") uid: String,
        @Query("page") page: Int
    ): Call<ResponseBody>

    @GET("/v6/user/giftList")
    fun getMyGiftList(
        @Query("uid") uid: String,
        @Query("page") page: Int,
        @Query("lastItem") lastItem: String
    ): Call<ResponseBody>

    @GET("/v6/user/delGift")
    fun deleteMyGift(
        @Query("docId") docId: String,
        @Query("gift") gift: String
    ): Call<ResponseBody>

    @GET("/v6/user/editorDyhList")
    fun getEditorDyhList(
        @Query("showNews") showNews: Int = 1,
        @Query("showType") showType: Int = 1,
        @Query("page") page: Int
    ): Call<ResponseBody>

    @GET("/v6/account/checkLoginInfo")
    fun checkLoginInfo(@Query("checkInit") checkInit: Int = 1): Call<ResponseBody>

    @GET("/v6/account/loadConfig")
    fun loadAccountConfig(@Query("key") key: String): Call<ResponseBody>

    @POST("/v6/account/updateConfig")
    @FormUrlEncoded
    fun updateAccountConfig(
        @Field("key") key: String,
        @Field("value") value: String
    ): Call<ResponseBody>

    @GET("/v6/notificationV18/list")
    fun getNotificationList(@Query("page") page: Int): Call<ResponseBody>

    @POST("/v6/notification/clearCount")
    @FormUrlEncoded
    fun clearNotificationCount(@Field("type") type: String = "notification"): Call<ResponseBody>

    @POST("/v6/notificationV18/deleteAll")
    @FormUrlEncoded
    fun deleteAllNotifications(@Field("type") type: String = "notification"): Call<ResponseBody>

    @POST("/v6/notificationV18/read")
    @FormUrlEncoded
    fun readNotification(
        @Field("id") id: String,
        @Field("type") type: String
    ): Call<ResponseBody>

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

    @GET("/v6/user/htmlFeedList")
    fun getUserHtmlFeed(
        @Query("uid") uid: String,
        @Query("page") page: Int,
        @Query("lastItem") lastItem: String?
    ): Call<HomeFeedResponse>

    @GET("/v6/user/questionAndAnswerList")
    fun getUserQuestionAndAnswer(
        @Query("uid") uid: String,
        @Query("page") page: Int,
        @Query("lastItem") lastItem: String?
    ): Call<HomeFeedResponse>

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
        @Query("title") title: String?,
        @Query("subTitle") subTitle: String?,
        @Query("lastItem") lastItem: String?,
        @Query("page") page: Int,
        @Query("firstItem") firstItem: String? = null,
        @Query("pageContext") pageContext: String? = null
    ): Call<HomeFeedResponse>

    @GET("/v6/page/dataList")
    fun getDataListRaw(
        @Query("url") url: String,
        @Query("title") title: String?,
        @Query("subTitle") subTitle: String?,
        @Query("lastItem") lastItem: String?,
        @Query("page") page: Int,
        @Query("firstItem") firstItem: String? = null,
        @Query("pageContext") pageContext: String? = null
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

    @GET("/v6/message/delete")
    fun deleteChatMessage(
        @Query("ukey") ukey: String,
        @Query("id") id: String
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
