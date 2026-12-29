package com.chunman.nativeapp.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.view.MotionEvent
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.chunman.nativeapp.ChunmanContainer
import com.chunman.nativeapp.core.AppConfig
import com.forumhub.core.WebViewProfileBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import kotlin.coroutines.resume

@Composable
internal fun SignInWebPanel(
    container: ChunmanContainer,
    pageUrl: String,
    enabled: Boolean,
    onCheckStatus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sites = remember(container, pageUrl) {
        (AppConfig.ALL_FORUM_BASE_URLS + container.settingsStore.activeBaseUrl())
            .mapNotNull { it.toHttpUrlOrNull() }
    }
    val page = remember(pageUrl, sites) {
        pageUrl.toHttpUrlOrNull()?.takeIf {
            it.belongsTo(sites) && it.encodedPath.endsWith(AppConfig.PATH_SIGN.substringBefore('?')) && it.hasSignQuery()
        }
    }
    if (page == null) {
        Text("签到页地址无效", modifier = modifier)
        return
    }

    key(container, pageUrl) {
        val scope = rememberCoroutineScope()
        val checkStatus by rememberUpdatedState(onCheckStatus)
        val panel = remember { SignInPanelClient(page, sites, scope) { checkStatus() } }
        val visible = panel.expanded || panel.state == PanelState.Widget
        val height = if (panel.expanded) 460.dp else 150.dp
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = panel.hint,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (panel.state == PanelState.Failed) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (panel.state == PanelState.Failed) {
                        TextButton(onClick = panel::retry) { Text("重试") }
                    } else {
                        TextButton(onClick = panel::togglePage, enabled = !panel.submitting) {
                            Text(if (panel.expanded) "收起原页" else "展开原页")
                        }
                    }
                }
                if (panel.state != PanelState.Failed && panel.progress in 1..99) {
                    LinearProgressIndicator(progress = { panel.progress / 100f }, modifier = Modifier.fillMaxWidth())
                }
                Box(Modifier.fillMaxWidth().height(if (visible) height else 1.dp).clipToBounds()) {
                    AndroidView(
                        modifier = Modifier.fillMaxWidth().requiredHeight(height).alpha(if (visible) 1f else 0f),
                        factory = { context -> panel.createView(context, container) },
                        onReset = null,
                        onRelease = panel::release,
                        update = { view ->
                            view.isEnabled = visible && enabled
                            view.isFocusable = view.isEnabled
                            view.isFocusableInTouchMode = view.isEnabled
                            view.importantForAccessibility = if (view.isEnabled) View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
                                else View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                        }
                    )
                }
                if (!panel.expanded && (panel.canSubmit || panel.state == PanelState.Loading || panel.submitting)) {
                    Button(
                        enabled = enabled && panel.canSubmit && !panel.submitting,
                        onClick = panel::submit,
                        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
                    ) {
                        Text(if (panel.submitting) "正在签到…" else "立即签到")
                    }
                }
            }
        }
    }
}

private enum class PanelState { Loading, Ready, Widget, Signed, Unsupported, Failed }

private class SignInPanelClient(
    private val page: HttpUrl,
    private val sites: List<HttpUrl>,
    private val scope: CoroutineScope,
    private val checkStatus: () -> Unit
) : WebViewClient() {
    private var webView: WebView? = null
    private var source: String? = null
    private var layoutJob: Job? = null
    private var submitJob: Job? = null
    private var loaded = false
    private var signedReported = false
    private var blocked by mutableStateOf(false)
    var state by mutableStateOf(PanelState.Loading)
        private set
    var progress by mutableIntStateOf(0)
        private set
    var expanded by mutableStateOf(false)
        private set
    var submitting by mutableStateOf(false)
        private set

    val canSubmit get() = state == PanelState.Ready || state == PanelState.Widget
    val hint get() = when {
        expanded -> "在原页签到后，请刷新状态"
        state == PanelState.Failed -> "签到页加载失败"
        state == PanelState.Unsupported -> "请在原页完成签到"
        state == PanelState.Signed -> "请刷新确认签到状态"
        submitting -> "正在等待站点确认…"
        blocked && state != PanelState.Widget -> "请展开原页完成验证"
        state == PanelState.Widget -> if (blocked) "请先完成验证，再次签到" else "完成下方验证后签到"
        state == PanelState.Ready -> "今日签到"
        else -> "正在加载签到页…"
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun createView(context: Context, container: ChunmanContainer): WebView {
        source = runCatching { context.assets.open("chunman_sign_panel.js").bufferedReader().use { it.readText() } }.getOrNull()
        return object : WebView(context) {
            override fun dispatchTouchEvent(event: MotionEvent): Boolean {
                if (!isEnabled) return false
                if (event.actionMasked == MotionEvent.ACTION_DOWN) parent?.requestDisallowInterceptTouchEvent(true)
                return super.dispatchTouchEvent(event)
            }
        }.apply {
            val manager = WebViewProfileBridge.attachProfile(this, container.webViewProfileName)
            manager.setAcceptCookie(true)
            manager.setAcceptThirdPartyCookies(this, true)
            container.cookieStore.syncToWebView()
            settings.apply {
                allowFileAccess = false
                allowContentAccess = false
                javaScriptEnabled = true
                domStorageEnabled = true
                useWideViewPort = true
                loadWithOverviewMode = true
                builtInZoomControls = true
                displayZoomControls = false
                userAgentString = container.identity().userAgent.ifBlank { AppConfig.effectiveUserAgent() }
            }
            webViewClient = this@SignInPanelClient
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView, newProgress: Int) {
                    this@SignInPanelClient.progress = newProgress
                }
            }
            webView = this
            loadUrl(page.toString())
        }
    }

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        val url = request.url.toString()
        if (!request.isForMainFrame && url == "about:blank") return false
        val target = url.toHttpUrlOrNull() ?: return true
        return request.isForMainFrame && !target.belongsTo(sites)
    }

    override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
        layoutJob?.cancel()
        loaded = false
        blocked = false
        state = PanelState.Loading
        if (url?.toHttpUrlOrNull()?.belongsTo(sites) != true) {
            view.stopLoading()
            fail()
        }
    }

    override fun onPageFinished(view: WebView, url: String?) {
        if (view !== webView || state == PanelState.Failed || loaded) return
        if (url?.substringBefore('#') != view.url?.substringBefore('#') &&
            (!matchesSignPage(url) || !matchesSignPage(view.url))) return
        loaded = true
        if (!expanded) inspect()
    }

    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
        if (request.isForMainFrame) fail()
    }

    private fun fail() {
        layoutJob?.cancel()
        loaded = false
        expanded = false
        state = PanelState.Failed
    }

    fun retry() {
        state = PanelState.Loading
        webView?.loadUrl(page.toString())
    }

    fun togglePage() {
        layoutJob?.cancel()
        expanded = !expanded
        state = PanelState.Loading
        if (!loaded) return
        if (expanded) layoutJob = scope.launch { evaluate("expand") } else inspect()
    }

    private fun inspect() {
        layoutJob?.cancel()
        if (!onSignPage()) {
            state = PanelState.Unsupported
            return
        }
        layoutJob = scope.launch {
            for (pause in longArrayOf(0, 500, 1500, 3000)) {
                delay(pause)
                when (evaluate("inspect")) {
                    "widget" -> {
                        signedReported = false
                        state = PanelState.Widget
                        return@launch
                    }
                    "ready" -> {
                        signedReported = false
                        state = PanelState.Ready
                    }
                    "signed" -> {
                        reportSigned()
                        return@launch
                    }
                    else -> if (pause > 0) state = PanelState.Unsupported
                }
            }
        }
    }

    fun submit() {
        if (submitting || expanded || !canSubmit) return
        submitting = true
        blocked = false
        layoutJob?.cancel()
        submitJob = scope.launch {
            when (val response = evaluate("submit")) {
                "submitted" -> {
                    if (state == PanelState.Ready) inspect()
                    delay(1600)
                    if (webView != null && !signedReported) checkStatus()
                }
                "signed" -> reportSigned()
                "blocked" -> {
                    blocked = true
                    if (state == PanelState.Ready) inspect()
                }
                else -> {
                    if (response == "unsupported" && state == PanelState.Widget) blocked = true
                    else if (canSubmit) state = PanelState.Unsupported
                }
            }
            submitting = false
        }
    }

    private fun reportSigned() {
        state = PanelState.Signed
        if (!signedReported) {
            signedReported = true
            checkStatus()
        }
    }

    private fun matchesSignPage(url: String?): Boolean {
        val target = url?.toHttpUrlOrNull() ?: return false
        return target.belongsTo(listOf(page)) && target.encodedPath == page.encodedPath && target.hasSignQuery()
    }

    private fun onSignPage() = loaded && matchesSignPage(webView?.url)

    private suspend fun evaluate(action: String): String? {
        val view = webView ?: return null
        val script = source ?: return null
        if (!onSignPage()) return null
        val response = withTimeoutOrNull(3000) {
            suspendCancellableCoroutine<String> { result ->
                view.evaluateJavascript("($script)('$action')") { raw ->
                    if (!result.isActive) return@evaluateJavascript
                    val value = raw.orEmpty().removeSurrounding("\"")
                    if (value == "widget") {
                        view.postVisualStateCallback(0, object : WebView.VisualStateCallback() {
                            override fun onComplete(requestId: Long) = result.resume(value)
                        })
                    } else result.resume(value)
                }
            }
        }
        return response?.takeIf { it == "submitted" || onSignPage() }
    }

    fun release(released: WebView) {
        webView = null
        layoutJob?.cancel()
        submitJob?.cancel()
        released.stopLoading()
        released.webChromeClient = null
        released.webViewClient = WebViewClient()
        released.destroy()
    }
}

private fun HttpUrl.hasSignQuery(): Boolean =
    querySize == 2 && queryParameter("id") == AppConfig.PATH_SIGN.substringAfter("id=") && queryParameter("mobile") == "2"

private fun HttpUrl.belongsTo(sites: List<HttpUrl>): Boolean =
    username.isEmpty() && password.isEmpty() && sites.any { site ->
        scheme == site.scheme && host == site.host && port == site.port
    }
