package com.chunman.nativeapp.core

import android.content.Context
import com.forumhub.core.WebViewProfileBridge
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

class CookieStore(
    context: Context,
    private val settingsStore: SettingsStore,
    prefsName: String = "chunman_cookies",
    val webViewProfileName: String = WebViewProfileBridge.profileNameFor("chunman", "default"),
    private val onSessionCleared: () -> Unit = {}
) : CookieJar {

    private val prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
    private val cookiesMap = ConcurrentHashMap<String, String>()

    private val _isLoggedIn = MutableStateFlow(false)
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()

    private val _cookieCount = MutableStateFlow(0)
    val cookieCount: StateFlow<Int> = _cookieCount.asStateFlow()

    var purgedPoisonedTemplateCookieOnStart: Boolean = false
        private set

    init {
        loadFromPrefs()
        syncToWebView()
    }

    private fun isBlockedTemplateCookie(name: String): Boolean {
        val lower = name.trim().lowercase()
        return lower == "mobile" || lower.endsWith("_mobile")
    }

    private fun loadFromPrefs() {
        val raw = prefs.getString(KEY_COOKIES_JSON, null) ?: return
        var removedBlocked = false
        runCatching {
            val obj = JSONObject(raw)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optString(k, "")
                if (isBlockedTemplateCookie(k)) {
                    removedBlocked = true
                    continue
                }
                if (k.isNotBlank() && v.isNotBlank()) {
                    cookiesMap[k] = v
                }
            }
        }
        if (removedBlocked) {
            purgedPoisonedTemplateCookieOnStart = true
            persist()
        } else {
            refreshLoginState()
        }
    }

    private fun persist() {
        val obj = JSONObject()
        cookiesMap.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString(KEY_COOKIES_JSON, obj.toString()).apply()
        refreshLoginState()
    }

    private fun refreshLoginState() {
        _cookieCount.value = cookiesMap.size
        _isLoggedIn.value = cookiesMap.entries.any { (k, v) ->
            k.contains(AppConfig.LOGIN_COOKIE_KEY) && v.isNotBlank() && v != "deleted"
        }
    }

    /**
     * Imports either Netscape HTTP Cookie File text (tab-separated lines)
     * or a standard HTTP "Cookie:" header string ("a=1; b=2").
     * Returns the number of cookies imported.
     */
    fun importRawCookies(rawInput: String, syncBackToWebView: Boolean = true): Int {
        val parsed = linkedMapOf<String, String>()
        val lines = rawInput.lines()

        var netscapeFound = false
        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) continue

            val effective = if (trimmed.startsWith("#HttpOnly_", ignoreCase = true)) {
                trimmed.removePrefix("#HttpOnly_").removePrefix("#httponly_")
            } else if (trimmed.startsWith("#")) {
                continue
            } else {
                trimmed
            }

            if (effective.contains('\t')) {
                val parts = effective.split('\t')
                if (parts.size >= 7) {
                    val name = parts[5].trim()
                    val value = parts[6].trim()
                    if (name.isNotBlank() && value.isNotBlank() && !isBlockedTemplateCookie(name)) {
                        parsed[name] = value
                        netscapeFound = true
                    }
                }
            }
        }

        if (!netscapeFound) {
            val cleaned = rawInput
                .replace("\r", " ")
                .replace("\n", ";")
                .removePrefix("Cookie:")
                .removePrefix("cookie:")
            for (pair in cleaned.split(';')) {
                val idx = pair.indexOf('=')
                if (idx > 0) {
                    val name = pair.substring(0, idx).trim()
                    val value = pair.substring(idx + 1).trim()
                    if (name.isNotBlank() && value.isNotBlank() &&
                        !isBlockedTemplateCookie(name) &&
                        !name.startsWith("http", ignoreCase = true)
                    ) {
                        parsed[name] = value
                    }
                }
            }
        }

        if (parsed.isNotEmpty()) {
            cookiesMap.putAll(parsed)
            persist()
            if (syncBackToWebView) {
                syncToWebView()
            }
        }
        return parsed.size
    }

    fun clearanceTokenSnapshot(): String = cookiesMap["cf_clearance"].orEmpty()

    fun exportHeaderString(): String =
        cookiesMap.entries
            .filterNot { (k, _) -> isBlockedTemplateCookie(k) }
            .joinToString("; ") { (k, v) -> "$k=$v" }

    fun domainUrls(): List<String> = buildList {
        addAll(AppConfig.ALL_FORUM_BASE_URLS)
        val active = settingsStore.activeBaseUrl()
        if (active.isNotBlank() && active !in this) add(active)
    }

    fun syncToWebView() {
        runCatching {
            val manager = WebViewProfileBridge.cookieManagerFor(webViewProfileName)
            manager.setAcceptCookie(true)
            val targets = domainUrls()
            for (baseUrl in targets) {
                val secureSuffix = if (baseUrl.startsWith("https://", ignoreCase = true)) "; Secure" else ""
                // Purge any poisoned *_mobile=no cookie inside WebView's own cookie store
                val existing = manager.getCookie(baseUrl).orEmpty()
                val mobileNames = mutableSetOf("FERN_2132_mobile", "mobile")
                for (pair in existing.split(';')) {
                    val k = pair.substringBefore('=').trim()
                    if (k.isNotBlank() && isBlockedTemplateCookie(k)) {
                        mobileNames.add(k)
                    }
                }
                for (mk in mobileNames) {
                    manager.setCookie(
                        baseUrl,
                        "$mk=; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Max-Age=0; Path=/$secureSuffix"
                    )
                }
                for ((k, v) in cookiesMap) {
                    if (isBlockedTemplateCookie(k)) continue
                    manager.setCookie(baseUrl, "$k=$v; Path=/$secureSuffix")
                }
            }
            manager.flush()
        }
    }

    fun pullFromWebView(url: String = settingsStore.activeBaseUrl()): Boolean {
        return runCatching {
            val manager = WebViewProfileBridge.cookieManagerFor(webViewProfileName)
            manager.flush()
            val urls = buildSet {
                if (url.isNotBlank()) add(url)
                add(settingsStore.activeBaseUrl())
            }
            var totalImported = 0
            for (target in urls) {
                val header = manager.getCookie(target) ?: continue
                totalImported += importRawCookies(header, syncBackToWebView = false)
            }
            totalImported > 0 && _isLoggedIn.value
        }.getOrDefault(false)
    }

    fun clearAll() {
        cookiesMap.clear()
        prefs.edit().clear().apply()
        refreshLoginState()
        WebViewProfileBridge.clearProfileWebData(webViewProfileName, domainUrls())
        onSessionCleared()
    }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (!isMatchingDomain(url.host)) return
        var changed = false
        for (c in cookies) {
            if (isBlockedTemplateCookie(c.name)) {
                if (cookiesMap.remove(c.name) != null) changed = true
                continue
            }
            if (c.value == "deleted" || c.expiresAt <= System.currentTimeMillis()) {
                if (cookiesMap.remove(c.name) != null) changed = true
            } else {
                val prev = cookiesMap.put(c.name, c.value)
                if (prev != c.value) changed = true
            }
        }
        if (changed) {
            persist()
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        if (!isMatchingDomain(url.host)) return emptyList()
        return cookiesMap.entries
            .filterNot { (k, _) -> isBlockedTemplateCookie(k) }
            .map { (k, v) ->
                Cookie.Builder()
                    .name(k)
                    .value(v)
                    .domain(url.host)
                    .path("/")
                    .build()
            }
    }

    private fun isMatchingDomain(host: String): Boolean {
        if (AppConfig.isForumHost(host)) return true
        val activeHost = runCatching {
            android.net.Uri.parse(settingsStore.activeBaseUrl()).host
        }.getOrNull()
        return !activeHost.isNullOrBlank() && host.equals(activeHost, ignoreCase = true)
    }

    companion object {
        private const val KEY_COOKIES_JSON = "cookies_json"
    }
}
