package com.chunman.nativeapp.ui.components

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.chunman.nativeapp.ChunmanApp
import com.chunman.nativeapp.core.AppConfig
import com.chunman.nativeapp.core.ShieldDetector
import com.forumhub.core.WebViewProfileBridge
import kotlinx.coroutines.delay
import org.json.JSONObject

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebViewScreen(
    initialUrl: String,
    initialTitle: String = "网页浏览",
    closeOnLoginSuccess: Boolean = false,
    isShieldVerifyMode: Boolean = false,
    shieldReason: String = "",
    onBack: () -> Unit,
    onVerified: (() -> Unit)? = null,
    onOpenThread: ((tid: String) -> Unit)? = null
) {
    val context = LocalContext.current
    val container = remember { ChunmanApp.instance }
    val cookieStore = container.cookieStore
    val httpClient = container.httpClient
    val settingsStore = container.settingsStore
    val accountUserAgent = remember(container.accountId) { container.identity().userAgent }

    var pageTitle by remember { mutableStateOf(initialTitle) }
    var currentUrl by remember { mutableStateOf(initialUrl) }
    var progress by remember { mutableIntStateOf(0) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var fileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    var customFullscreenView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    val wasLoggedInInitially = remember { cookieStore.isLoggedIn.value }
    val initialClearance = remember { cookieStore.clearanceTokenSnapshot() }
    var sawChallengePage by remember { mutableStateOf(false) }
    var autoCompleted by remember { mutableStateOf(false) }
    val tidRegex = remember { Regex("""tid=(\d+)""") }

    fun finishVerification(auto: Boolean) {
        if (autoCompleted) return
        autoCompleted = true
        cookieStore.pullFromWebView(currentUrl)
        httpClient.evictStaleConnections()
        Toast.makeText(
            context,
            if (auto) "安全验证已通过，正在返回原生页面" else "已同步验证 Cookie 并返回原生页面",
            Toast.LENGTH_SHORT
        ).show()
        (onVerified ?: onBack).invoke()
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        fileCallback?.onReceiveValue(if (uris.isEmpty()) null else uris.toTypedArray())
        fileCallback = null
    }

    BackHandler {
        when {
            customFullscreenView != null -> {
                customViewCallback?.onCustomViewHidden()
                customFullscreenView = null
                customViewCallback = null
            }

            !isShieldVerifyMode && webViewRef?.canGoBack() == true -> webViewRef?.goBack()
            else -> {
                cookieStore.pullFromWebView(currentUrl)
                onBack()
            }
        }
    }

    DisposableEffect(Unit) {
        cookieStore.syncToWebView()
        onDispose {
            cookieStore.pullFromWebView(currentUrl)
            webViewRef?.destroy()
        }
    }

    // Periodically pull fresh cf_clearance / WAF cookies while user interacts with challenge widgets
    LaunchedEffect(isShieldVerifyMode) {
        if (!isShieldVerifyMode) return@LaunchedEffect
        while (!autoCompleted) {
            delay(1200L)
            cookieStore.pullFromWebView(currentUrl)
        }
    }

    if (customFullscreenView != null) {
        AndroidView(
            factory = { ctx ->
                FrameLayout(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    (customFullscreenView?.parent as? ViewGroup)?.removeView(customFullscreenView)
                    addView(customFullscreenView)
                }
            },
            modifier = Modifier.fillMaxSize()
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = pageTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        cookieStore.pullFromWebView(currentUrl)
                        onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { webViewRef?.reload() }) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "刷新")
                    }
                    if (isShieldVerifyMode) {
                        TextButton(onClick = { finishVerification(auto = false) }) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("已完成验证")
                        }
                    } else {
                        IconButton(onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl)))
                            }
                        }) {
                            Icon(Icons.Outlined.OpenInBrowser, contentDescription = "浏览器打开")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (isShieldVerifyMode) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = buildString {
                                if (shieldReason.isNotBlank()) append("当前状态：$shieldReason。")
                                append("请在此完成人机/安全验证，通过后会自动同步 Cookie 返回；如页面已正常加载，也可直接点击右上角「已完成验证」。")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
            if (progress in 1..99) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Box(modifier = Modifier.fillMaxSize()) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            webViewRef = this
                            val cm = WebViewProfileBridge.attachProfile(this, container.webViewProfileName)
                            cm.setAcceptCookie(true)
                            cm.setAcceptThirdPartyCookies(this, true)
                            cookieStore.syncToWebView()

                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                useWideViewPort = true
                                loadWithOverviewMode = true
                                builtInZoomControls = true
                                displayZoomControls = false
                                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                                mediaPlaybackRequiresUserGesture = false
                                val desiredUa = accountUserAgent.ifBlank { AppConfig.effectiveUserAgent() }
                                if (desiredUa.isNotBlank() && userAgentString != desiredUa) {
                                    userAgentString = desiredUa
                                }
                                textZoom = (settingsStore.readerFontScale.value * 100).toInt()
                            }

                            addJavascriptInterface(
                                object {
                                    @JavascriptInterface
                                    fun goBack() {
                                        (ctx as? Activity)?.runOnUiThread { onBack() }
                                    }

                                    @JavascriptInterface
                                    fun openInBrowser(url: String) {
                                        runCatching {
                                            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                        }
                                    }
                                },
                                "AndroidBridge"
                            )

                            // Native Chromium networking (no OkHttp interception) so Cloudflare / Turnstile / WAF challenges pass cleanly
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val target = request?.url?.toString() ?: return false
                                    if (!target.startsWith("http://") && !target.startsWith("https://")) {
                                        runCatching {
                                            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
                                        }
                                        return true
                                    }
                                    if (!isShieldVerifyMode &&
                                        request.hasGesture() &&
                                        onOpenThread != null &&
                                        !closeOnLoginSuccess &&
                                        target.contains("mod=viewthread") &&
                                        !initialUrl.contains("mod=viewthread")
                                    ) {
                                        val tid = tidRegex.find(target)?.groupValues?.getOrNull(1)
                                        if (!tid.isNullOrBlank()) {
                                            onOpenThread(tid)
                                            return true
                                        }
                                    }
                                    return false
                                }

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    if (url != null) {
                                        currentUrl = url
                                        checkCookieSync(url)
                                    }
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    view?.evaluateJavascript(
                                        "javascript:if(typeof hideloadingOverlay==='function'){hideloadingOverlay();}",
                                        null
                                    )
                                    if (url != null) {
                                        currentUrl = url
                                        checkCookieSync(url)
                                        if (isShieldVerifyMode && !autoCompleted) {
                                            inspectShieldCompletion(view, url)
                                        }
                                    }
                                }

                                private fun checkCookieSync(url: String) {
                                    val nowLoggedIn = cookieStore.pullFromWebView(url)
                                    if (closeOnLoginSuccess && !wasLoggedInInitially && nowLoggedIn) {
                                        Toast.makeText(ctx, "登录成功，已同步 Cookie", Toast.LENGTH_SHORT).show()
                                        onBack()
                                    }
                                }

                                private fun inspectShieldCompletion(view: WebView?, url: String) {
                                    val host = runCatching { Uri.parse(url).host }.getOrNull()
                                    if (!AppConfig.isForumHost(host) &&
                                        !url.startsWith(settingsStore.activeBaseUrl(), ignoreCase = true)
                                    ) {
                                        return
                                    }
                                    view?.evaluateJavascript(
                                        "(function(){return JSON.stringify({t:document.title||'',h:(document.documentElement?document.documentElement.innerHTML.slice(0,4500):'')});})();"
                                    ) { raw ->
                                        if (autoCompleted || raw.isNullOrBlank() || raw == "null") return@evaluateJavascript
                                        runCatching {
                                            val decoded = JSONObject("{\"v\":$raw}").optString("v")
                                            val obj = JSONObject(decoded)
                                            val docTitle = obj.optString("t")
                                            val htmlSample = obj.optString("h")
                                            val stillChallenge = ShieldDetector.isChallengePageSnapshot(docTitle, htmlSample)
                                            if (stillChallenge) {
                                                sawChallengePage = true
                                                return@runCatching
                                            }
                                            cookieStore.pullFromWebView(url)
                                            val currentClearance = cookieStore.clearanceTokenSnapshot()
                                            val clearanceUpdated = currentClearance.isNotBlank() && currentClearance != initialClearance
                                            val looksRealForum = htmlSample.contains("discuz_uid") ||
                                                htmlSample.contains("ainuo_vtitle") ||
                                                htmlSample.contains("ainuoloadmore") ||
                                                htmlSample.contains("bbs_bm") ||
                                                htmlSample.contains("postlist") ||
                                                docTitle.contains("春满四合院")
                                            if ((sawChallengePage || clearanceUpdated) && looksRealForum) {
                                                finishVerification(auto = true)
                                            }
                                        }
                                    }
                                }
                            }

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    progress = newProgress
                                }

                                override fun onReceivedTitle(view: WebView?, title: String?) {
                                    if (!title.isNullOrBlank()) {
                                        if (isShieldVerifyMode &&
                                            (title.contains("Just a moment", ignoreCase = true) ||
                                                title.contains("请稍候") ||
                                                title.contains("Attention Required", ignoreCase = true))
                                        ) {
                                            sawChallengePage = true
                                            pageTitle = "正在通过安全验证..."
                                        } else {
                                            pageTitle = if (isShieldVerifyMode) "安全过盾验证" else title
                                        }
                                    }
                                }

                                override fun onShowFileChooser(
                                    webView: WebView?,
                                    filePathCallback: ValueCallback<Array<Uri>>?,
                                    fileChooserParams: FileChooserParams?
                                ): Boolean {
                                    fileCallback?.onReceiveValue(null)
                                    fileCallback = filePathCallback
                                    val accept = fileChooserParams?.acceptTypes
                                        ?.filter { it.isNotBlank() }
                                        ?.toTypedArray()
                                        ?.takeIf { it.isNotEmpty() }
                                        ?: arrayOf("*/*")
                                    filePicker.launch(accept)
                                    return true
                                }

                                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                    customFullscreenView = view
                                    customViewCallback = callback
                                }

                                override fun onHideCustomView() {
                                    customViewCallback?.onCustomViewHidden()
                                    customFullscreenView = null
                                    customViewCallback = null
                                }
                            }

                            loadUrl(initialUrl)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
