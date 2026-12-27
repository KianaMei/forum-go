package com.sxsy.nativeapp.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import com.forumhub.core.WebViewProfileBridge
import com.sxsy.nativeapp.SxsyApp
import com.sxsy.nativeapp.core.AppConfig
import com.sxsy.nativeapp.core.ShieldDetector
import kotlinx.coroutines.delay
import org.json.JSONObject

/**
 * Dedicated Cloudflare / WAF verification channel.
 * Strictly for clearing shield challenges natively via Chromium and syncing clearance cookies back to OkHttp.
 */
@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebViewScreen(
    initialUrl: String,
    initialTitle: String = "Cloudflare 验证通道",
    shieldReason: String = "",
    onBack: () -> Unit,
    onVerified: () -> Unit = onBack
) {
    val context = LocalContext.current
    val container = remember { SxsyApp.instance }
    val cookieStore = container.cookieStore
    val httpClient = container.httpClient
    val settingsStore = container.settingsStore
    val accountUserAgent = remember(container.accountId) { container.identity().userAgent }

    var pageTitle by remember { mutableStateOf(initialTitle.ifBlank { "安全过盾验证" }) }
    var currentUrl by remember { mutableStateOf(initialUrl) }
    var progress by remember { mutableIntStateOf(0) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val initialClearance = remember { cookieStore.clearanceTokenSnapshot() }
    var sawChallengePage by remember { mutableStateOf(false) }
    var autoCompleted by remember { mutableStateOf(false) }

    fun finishVerification(auto: Boolean) {
        if (autoCompleted) return
        autoCompleted = true
        cookieStore.pullFromWebView(currentUrl)
        httpClient.evictStaleConnections()
        Toast.makeText(
            context,
            if (auto) "安全验证已通过，正在返回原生页面" else "已同步验证 Cookie 并返回原生界面",
            Toast.LENGTH_SHORT
        ).show()
        onVerified()
    }

    BackHandler {
        cookieStore.pullFromWebView(currentUrl)
        onBack()
    }

    DisposableEffect(Unit) {
        cookieStore.syncToWebView()
        onDispose {
            cookieStore.pullFromWebView(currentUrl)
            webViewRef?.destroy()
        }
    }

    LaunchedEffect(Unit) {
        while (!autoCompleted) {
            delay(1200L)
            cookieStore.pullFromWebView(currentUrl)
        }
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
                    TextButton(onClick = { finishVerification(auto = false) }) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("已完成验证")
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
                            append("完成人机/安全校验后会自动同步 Cookie 返回；如页面已正常显示内容，也可点击右上角「已完成验证」。")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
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
                                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                                val desiredUa = accountUserAgent.ifBlank { AppConfig.effectiveUserAgent() }
                                if (desiredUa.isNotBlank() && userAgentString != desiredUa) {
                                    userAgentString = desiredUa
                                }
                            }

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean = false

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    if (url != null) {
                                        currentUrl = url
                                        cookieStore.pullFromWebView(url)
                                    }
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    if (url != null) {
                                        currentUrl = url
                                        cookieStore.pullFromWebView(url)
                                        if (!autoCompleted) {
                                            inspectShieldCompletion(view, url)
                                        }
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
                                            if (ShieldDetector.isChallengePageSnapshot(docTitle, htmlSample)) {
                                                sawChallengePage = true
                                                return@runCatching
                                            }
                                            cookieStore.pullFromWebView(url)
                                            val currentClearance = cookieStore.clearanceTokenSnapshot()
                                            val clearanceUpdated = currentClearance.isNotBlank() && currentClearance != initialClearance
                                            val looksRealForum = htmlSample.contains("discuz_uid") ||
                                                htmlSample.contains("postlist") ||
                                                htmlSample.contains("sxsy_mobile_palette") ||
                                                docTitle.contains("尚香书苑")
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
                                        if (title.contains("Just a moment", ignoreCase = true) ||
                                            title.contains("请稍候") ||
                                            title.contains("Attention Required", ignoreCase = true)
                                        ) {
                                            sawChallengePage = true
                                            pageTitle = "正在通过安全验证..."
                                        } else {
                                            pageTitle = "安全过盾验证"
                                        }
                                    }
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
