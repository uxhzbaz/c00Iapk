package com.example.c001apk.ui.applist

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.example.c001apk.adapter.LoadingState
import com.example.c001apk.logic.model.AppItem
import com.example.c001apk.logic.model.UpdateCheckResponse
import com.example.c001apk.logic.repository.NetworkRepo
import com.example.c001apk.ui.base.BaseViewModel
import com.example.c001apk.util.PrefManager
import com.example.c001apk.util.Utils
import com.example.c001apk.util.Utils.getBase64
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONObject
import rikka.core.content.pm.longVersionCodeCompat
import javax.inject.Inject

@HiltViewModel
class AppListViewModel @Inject constructor(
    private val networkRepo: NetworkRepo
) : BaseViewModel() {

    val setFab: MutableLiveData<Boolean> = MutableLiveData()
    val items: MutableLiveData<List<AppItem>> = MutableLiveData()
    val appsUpdate = ArrayList<UpdateCheckResponse.Data>()

    override fun fetchData() {}

    private fun fetchAppsUpdate(pkg: String) {
        viewModelScope.launch(Dispatchers.IO) {
            networkRepo.getAppsUpdate(pkg)
                .collect { result ->
                    result.getOrNull()?.let {
                        appsUpdate.clear()
                        appsUpdate.addAll(it)
                        setFab.postValue(true)
                    }
                }
        }

    }

    fun getItems(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            val appList = context.packageManager
                .getInstalledApplications(PackageManager.GET_SHARED_LIBRARY_FILES)
            val newItems = ArrayList<AppItem>()
            val updateCheckJsonObject = JSONObject()
            // 自定义限制上传：只有用户显式勾选（白名单内）的应用才参与更新检查上传。
            // 白名单为空 = 不上传任何安装列表信息。
            val whitelist = PrefManager.uploadAppWhitelist

            appList.forEach { info ->
                if (((info.flags and ApplicationInfo.FLAG_SYSTEM) != ApplicationInfo.FLAG_SYSTEM)) {
                    val packageInfo = context.packageManager.getPackageInfo(info.packageName, 0)

                    val appItem = AppItem().apply {
                        packageName = info.packageName
                        versionName =
                            "${packageInfo.versionName}(${packageInfo.longVersionCodeCompat})"
                        lastUpdateTime = packageInfo.lastUpdateTime
                    }

                    // 本地「应用」列表照常展示全部非系统应用（不上传）
                    if (appItem.packageName != "com.example.c001apk")
                        newItems.add(appItem)

                    // 上传载荷只收白名单内的应用
                    if (info.packageName != "com.example.c001apk"
                        && info.packageName in whitelist
                    )
                        updateCheckJsonObject.put(
                            info.packageName,
                            "0,${packageInfo.longVersionCodeCompat},${Utils.getInstalledAppMd5(info)}"
                        )
                }
            }

            isEnd = true
            items.postValue(newItems.sortedByDescending { it.lastUpdateTime })
            // 开关开启且白名单非空才发起上传
            if (PrefManager.isCheckUpdate && updateCheckJsonObject.length() > 0)
                fetchAppsUpdate(updateCheckJsonObject.toString().getBase64(false))
            loadingState.postValue(LoadingState.LoadingDone)
        }
    }

}