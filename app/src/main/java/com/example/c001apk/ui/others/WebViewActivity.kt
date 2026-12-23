package com.example.c001apk.ui.others

import com.example.c001apk.util.AppDataManager
import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build.VERSION.SDK_INT
import android.os.Bundle
import android.os.Environment
import android.util.Log
import android.view.KeyEvent
import android.view.Menu
import android.view.MenuItem
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.view.isVisible
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.example.c001apk.BuildConfig
import com.example.c001apk.R
import com.example.c001apk.databinding.ActivityWebViewBinding
import com.example.c001apk.ui.base.BaseActivity
import com.example.c001apk.ui.main.MainActivity
import com.example.c001apk.util.ActivityCollector
import com.example.c001apk.util.ClipboardUtil.copyText
import com.example.c001apk.util.IntentUtil
import com.example.c001apk.util.PrefManager
import com.example.c001apk.util.http2https
import com.google.android.material.appbar.AppBarLayout.ScrollingViewBehavior
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import java.net.URISyntaxException
import java.net.URLDecoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.system.exitProcess
class WebViewActivity : BaseActivity<ActivityWebViewBinding>() {

    private val link: String? by lazy { intent.getStringExtra("url") }
    private val isLogin: Boolean by lazy { intent.getBooleanExtra("isLogin", false) }

    /**
     * 可选的「编辑」目标地址。传入后工具栏右上角出现一个编辑按钮，
     * 点击即在当前 WebView 里加载该地址（例：我的装备页 → 编辑装备页）。
     */
    private val editUrl: String? by lazy { intent.getStringExtra("editUrl") }
    private var webView: WebView? = null
    private val loginLog = StringBuilder()

    private fun appendLog(tag: String, msg: String) {
        val line = "${SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()).format(Date())} [$tag] $msg"
        Log.d("WebViewLogin", line)
        loginLog.append(line).append('\n')
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setSupportActionBar(binding.toolBar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        if (BuildConfig.DEBUG) {
            WebView.setWebContentsDebuggingEnabled(true)
        }

        runCatching {
            webView = WebView(this).apply {
                layoutParams = CoordinatorLayout.LayoutParams(
                    CoordinatorLayout.LayoutParams.MATCH_PARENT,
                    CoordinatorLayout.LayoutParams.MATCH_PARENT
                ).apply {
                    behavior = ScrollingViewBehavior()
                }
            }
            binding.root.addView(webView)
        }.onFailure {
            MaterialAlertDialogBuilder(this)
                .setTitle("Failed to init WebView")
                .setMessage(it.message)
                .setPositiveButton(android.R.string.ok, null)
                .setNegativeButton("Log") { _, _ ->
                    MaterialAlertDialogBuilder(this)
                        .setTitle("Log")
                        .setMessage(it.stackTraceToString())
                        .setPositiveButton(android.R.string.ok, null)
                        .show()
                }
                .show()
        }

        if (isLogin) {
            val pkg = WebViewCompat.getCurrentWebViewPackage(this)
            appendLog(
                "ENV",
                "url=$link ua=${PrefManager.USER_AGENT} webView=${pkg?.packageName}:${pkg?.versionName} " +
                    "sdk=${SDK_INT} device=${android.os.Build.MANUFACTURER}/${android.os.Build.MODEL}"
            )
        }
        link?.let {
            loadUrlInWebView(it)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun loadUrlInWebView(url: String) {
        webView?.let {
            it.settings.apply {
                javaScriptEnabled = true
                blockNetworkImage = false
                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                domStorageEnabled = true
                databaseEnabled = true
                setSupportZoom(true)
                builtInZoomControls = true
                displayZoomControls = false
                cacheMode = WebSettings.LOAD_NO_CACHE
                defaultTextEncodingName = "UTF-8"
                allowContentAccess = true
                useWideViewPort = true
                loadWithOverviewMode = true
                javaScriptCanOpenWindowsAutomatically = true
                loadsImagesAutomatically = true
                allowFileAccess = false
                if (!isLogin) {
                    userAgentString = PrefManager.USER_AGENT
                }
                if (SDK_INT >= 32) {
                    if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
                        WebSettingsCompat.setAlgorithmicDarkeningAllowed(this, true)
                    }
                } else {
                    if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK)) {
                        val nightModeFlags =
                            resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                        if (nightModeFlags == Configuration.UI_MODE_NIGHT_YES) {
                            WebSettingsCompat.setForceDark(this, WebSettingsCompat.FORCE_DARK_ON)
                        }
                    }
                }
            }
            CookieManager.getInstance().apply {
                setAcceptCookie(true)
                setAcceptThirdPartyCookies(webView, true)
                // 登录调试流程从干净 cookie 开始，避免旧登录态干扰
                if (isLogin) removeAllCookies { }
                // 跨子域（m/www/api 等）注入登录态 cookie；具体逻辑见 applyCoolapkCookies
                if (PrefManager.isLogin) applyCoolapkCookies(url)
                flush()
                if (isLogin) {
                    appendLog(
                        "COOKIE",
                        "thirdPartyAllowed=${acceptThirdPartyCookies(webView)} " +
                            "hasCookie=${!getCookie("https://m.coolapk.com/").isNullOrEmpty()}"
                    )
                }
            }
            it.apply {
                setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
                    val fileName = URLDecoder.decode(
                        URLUtil.guessFileName(url, contentDisposition, mimetype),
                        "UTF-8"
                    )
                    MaterialAlertDialogBuilder(this@WebViewActivity).apply {
                        setTitle("确定下载？")
                        setMessage(fileName)
                        setNeutralButton("外部打开") { _, _ ->
                            try {
                                this@WebViewActivity.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                )
                            } catch (e: ActivityNotFoundException) {
                                Toast.makeText(this@WebViewActivity, "打开失败", Toast.LENGTH_SHORT)
                                    .show()
                                copyText(this@WebViewActivity, url)
                                e.printStackTrace()
                            }
                        }
                        setNegativeButton(android.R.string.cancel, null)
                        setPositiveButton(android.R.string.ok) { _, _ ->
                            try {
                                val request = DownloadManager.Request(Uri.parse(url))
                                    .setMimeType(mimetype)
                                    .addRequestHeader(
                                        "cookie",
                                        CookieManager.getInstance().getCookie(url)
                                    )
                                    .addRequestHeader("User-Agent", userAgent)
                                    .setTitle(fileName)
                                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                    .setDestinationInExternalPublicDir(
                                        Environment.DIRECTORY_DOWNLOADS,
                                        fileName
                                    )
                                val downloadManager =
                                    getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                                downloadManager.enqueue(request)
                            } catch (e: Exception) {
                                Toast.makeText(this@WebViewActivity, "下载失败", Toast.LENGTH_SHORT)
                                    .show()
                                copyText(this@WebViewActivity, url)
                                e.printStackTrace()
                            }
                        }
                        show()
                    }
                }
                webViewClient = object : WebViewClient() {
                    /**
                     * 每次跳页都重注入登录态 cookie，
                     * 覆盖从 m.coolapk.com 跳转到 www / api 等子域时丢失登录态的情况。
                     */
                    override fun onPageStarted(
                        view: WebView?, url: String?, favicon: android.graphics.Bitmap?
                    ) {
                        super.onPageStarted(view, url, favicon)
                        if (url != null && PrefManager.isLogin) applyCoolapkCookies(url)
                    }

                    override fun shouldOverrideUrlLoading(
                        webView: WebView?, request: WebResourceRequest?
                    ): Boolean {
                        request?.let {
                            try {
                                // 网页登录成功后会跳转到首页，此时提取登录 cookie
                                if (isLogin && request.url.toString() == "https://www.coolapk.com/") {
                                    val cookies = CookieManager.getInstance()
                                        .getCookie("https://www.coolapk.com/")
                                    fun cookie(name: String) = cookies
                                        ?.split(";")
                                        ?.map { it.trim() }
                                        ?.firstOrNull { it.startsWith("$name=") }
                                        ?.substringAfter("=")
                                    val uid = cookie("uid")
                                    val username = cookie("username")
                                    val token = cookie("token")
                                    if (!uid.isNullOrEmpty() && !username.isNullOrEmpty() && !token.isNullOrEmpty()) {
                                        PrefManager.uid = uid
                                        PrefManager.username = username
                                        PrefManager.token = token
                                        PrefManager.isLogin = true
                                        Toast.makeText(this@WebViewActivity, "登录成功", Toast.LENGTH_SHORT).show()
                                        AppDataManager.restartApp(this@WebViewActivity)
                                    } else {
                                        Toast.makeText(this@WebViewActivity, "网页登录失败", Toast.LENGTH_SHORT).show()
                                    }
                                    finish()
                                    return true
                                }
                                //处理intent协议
                                if (request.url.toString().startsWith("intent://")) {
                                    val intent: Intent
                                    try {
                                        intent = Intent.parseUri(
                                            request.url.toString(), Intent.URI_INTENT_SCHEME
                                        )
                                        intent.addCategory("android.intent.category.BROWSABLE")
                                        intent.component = null
                                        intent.selector = null
                                        val resolves =
                                            context.packageManager.queryIntentActivities(intent, 0)
                                        if (resolves.size > 0) {
                                            startActivityIfNeeded(intent, -1)
                                        }
                                        return true
                                    } catch (e: URISyntaxException) {
                                        e.printStackTrace()
                                    }
                                }
                                // 处理自定义scheme协议
                                if (!request.url.toString().startsWith("http")) {
                                    webView?.let {
                                        Snackbar.make(
                                            it,
                                            "当前网页将要打开外部链接，是否打开",
                                            Snackbar.LENGTH_SHORT
                                        ).setAction("打开") {
                                            try {
                                                val intent = Intent(
                                                    Intent.ACTION_VIEW,
                                                    Uri.parse(request.url.toString())
                                                )
                                                intent.flags =
                                                    (Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                                startActivity(intent)
                                            } catch (e: Exception) {
                                                Toast.makeText(
                                                    this@WebViewActivity,
                                                    "打开失败",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                                e.printStackTrace()
                                            }
                                        }.show()
                                    }
                                    return true
                                }
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        }
                        return super.shouldOverrideUrlLoading(webView, request)
                    }

                    override fun shouldInterceptRequest(
                        view: WebView?, request: WebResourceRequest?
                    ): android.webkit.WebResourceResponse? {
                        if (isLogin) {
                            appendLog(
                                "REQUEST",
                                "${request?.method} ${request?.url}"
                            )
                            if (request?.url?.host == "ir-sdk.dun.163.com") {
                                appendLog("BLOCK", "force-fail ${request.url} to avoid hang")
                                return android.webkit.WebResourceResponse(
                                    "text/plain", "utf-8", 403, "Forbidden",
                                    emptyMap(), java.io.ByteArrayInputStream(ByteArray(0))
                                )
                            }
                        }
                        return super.shouldInterceptRequest(view, request)
                    }

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: android.webkit.WebResourceError?
                    ) {
                        super.onReceivedError(view, request, error)
                        if (isLogin) {
                            appendLog(
                                "ERROR",
                                "url=${request?.url} mainFrame=${request?.isForMainFrame} " +
                                    "code=${error?.errorCode} desc=${error?.description}"
                            )
                        }
                    }

                    override fun onReceivedHttpError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        errorResponse: android.webkit.WebResourceResponse?
                    ) {
                        super.onReceivedHttpError(view, request, errorResponse)
                        if (isLogin) {
                            appendLog(
                                "HTTP_ERROR",
                                "url=${request?.url} status=${errorResponse?.statusCode} " +
                                    "reason=${errorResponse?.reasonPhrase}"
                            )
                        }
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        view?.evaluateJavascript(
                            "javascript:(function(){" +
                            "if(window.eruda) return;" +
                            "var s=document.createElement('script');" +
                            "s.src='https://cdn.jsdelivr.net/npm/eruda';" +
                            "document.body.appendChild(s);" +
                            "s.onload=function(){eruda.init()}" +
                            "})()",
                            null
                        )
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onConsoleMessage(consoleMessage: android.webkit.ConsoleMessage?): Boolean {
                        consoleMessage?.let {
                            Log.d("WebViewConsole", "${it.message()} -- line: ${it.lineNumber()}")
                            if (isLogin) {
                                appendLog(
                                    "CONSOLE",
                                    "${it.messageLevel()} ${it.message()} (${it.sourceId()}:${it.lineNumber()})"
                                )
                            }
                        }
                        return true
                    }

                    override fun onCloseWindow(window: WebView?) {
                        super.onCloseWindow(window)
                        finish()
                    }

                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        if (newProgress == 100) {
                            binding.progressBar.isVisible = false
                        } else {
                            binding.progressBar.isVisible = true
                            binding.progressBar.progress = newProgress
                        }
                    }

                    override fun onReceivedTitle(view: WebView, title: String) {
                        super.onReceivedTitle(view, title)
                        binding.toolBar.title = title
                    }
                }
                // 注意：这里**不能**带 X-Requested-With: com.coolapk.market。
                // 酷安 H5（m.coolapk.com）用它判定 ajax 请求，带上后整页会返回 JSON 片段
                // （实测 myDevice / editProductOwner / report 等页面都是如此），WebView 只能显示原始 JSON。
                loadUrl(url)
            }
        }
    }

    /**
     * 判断 url 是否命中 coolapk 主域（含所有子域）。
     * 用于决定是否需要注入登录态 cookie。
     */
    private fun isCoolapkHost(url: String): Boolean {
        val host = runCatching { Uri.parse(url).host?.lowercase() }.getOrNull() ?: return false
        return host == "coolapk.com" || host.endsWith(".coolapk.com")
    }

    /**
     * 把登录态 cookie 写入 WebView 的 CookieManager。
     * - 当目标 host 是 coolapk 子域时生效；
     * - 同时写到当前 host 与 .coolapk.com 域，使 cookie 在所有子域之间共享，
     *   解决从 m.coolapk.com 跳到 www / api 等子域后显示未登录的问题。
     */
    private fun applyCoolapkCookies(url: String) {
        if (!isCoolapkHost(url)) return
        val cookieManager = CookieManager.getInstance()
        val host = Uri.parse(url).host?.lowercase() ?: return
        val cookies = listOf(
            "DID=${PrefManager.SZLMID}",
            "forward=https://www.coolapk.com",
            "displayVersion=v14",
            "uid=${PrefManager.uid}",
            "username=${PrefManager.username}",
            "token=${PrefManager.token}",
        )
        cookies.forEach { value ->
            // 写到当前 host，确保该子域请求能立刻带上 cookie
            cookieManager.setCookie(url, "$value; path=/")
            // 再以 .coolapk.com 域写一份，覆盖之后跳转到其它子域的场景
            if (host != "m.coolapk.com") {
                cookieManager.setCookie(
                    "https://m.coolapk.com/",
                    "$value; domain=.coolapk.com; path=/"
                )
            }
        }
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.webview_menu, menu)
        // 只有显式传了 editUrl 的页面（如「我的装备」）才显示右上角编辑按钮
        menu?.findItem(R.id.editDevice)?.isVisible = editUrl != null
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            android.R.id.home -> finish()

            R.id.editDevice -> editUrl?.let { url ->
                applyCoolapkCookies(url)
                webView?.loadUrl(url)
            }

            R.id.refresh -> webView?.reload()

            R.id.copyLink -> {
                webView?.url?.let {
                    copyText(this, it.http2https)
                }
            }

            R.id.openInBrowser -> {
                webView?.url?.let {
                    val uri = Uri.parse(it.http2https)
                    val intent = Intent(Intent.ACTION_VIEW, uri)
                    try {
                        startActivity(intent)
                    } catch (e: ActivityNotFoundException) {
                        Toast.makeText(this, "打开失败", Toast.LENGTH_SHORT).show()
                        Log.w("error", "Activity was not found for intent, $intent")
                    }
                }
            }

            R.id.clearCache -> {
                webView?.apply {
                    clearHistory()
                    clearCache(true)
                    clearFormData()
                    Toast.makeText(this@WebViewActivity, "清除缓存成功", Toast.LENGTH_SHORT).show()
                }
            }

            R.id.shareLog -> {
                if (loginLog.isEmpty()) {
                    Toast.makeText(this, "暂无日志", Toast.LENGTH_SHORT).show()
                } else {
                    IntentUtil.shareText(this, loginLog.toString())
                }
            }
        }
        return true
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK && webView?.canGoBack() == true) {
            webView?.goBack()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onDestroy() {
        try {
            webView?.apply {
                loadDataWithBaseURL(null, "", "text/html", "utf-8", null)
                loadUrl("about:blank")
                parent?.let {
                    (it as ViewGroup).removeView(webView)
                }
                stopLoading()
                settings.javaScriptEnabled = false
                clearHistory()
                clearCache(true)
                removeAllViewsInLayout()
                removeAllViews()
                setOnTouchListener(null)
                setOnKeyListener(null)
                onFocusChangeListener = null
                webChromeClient = null
                onPause()
                destroy()
            }
            webView = null
        } catch (e: Throwable) {
            e.printStackTrace()
        }
        super.onDestroy()
        exitProcess(0)
    }
}
