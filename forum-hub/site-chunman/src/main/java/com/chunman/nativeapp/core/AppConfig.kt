package com.chunman.nativeapp.core

import android.content.Context
import android.webkit.WebSettings

enum class ForumLine(val key: String, val label: String, val desc: String, val baseUrl: String) {
    INTERNATIONAL(
        key = "international",
        label = "国际线路 (永久域名)",
        desc = "https://chunman4.com（代理/海外环境直连）",
        baseUrl = "https://chunman4.com"
    ),
    DEFAULT(
        key = "default",
        label = "默认线路 (防屏蔽域名)",
        desc = "https://chunman-app.uiyrewgf8734g932.com",
        baseUrl = "https://chunman-app.uiyrewgf8734g932.com"
    );

    companion object {
        fun fromKey(key: String?): ForumLine =
            entries.firstOrNull { it.key == key } ?: INTERNATIONAL
    }
}

enum class AppThemeMode(val key: String, val label: String) {
    SYSTEM("system", "跟随系统"),
    LIGHT("light", "晴空白"),
    DARK("dark", "曜石黑"),
    SEPIA("sepia", "护眼纸");

    companion object {
        fun fromKey(key: String?): AppThemeMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

object AppConfig {
    const val SECURITY_KEY = "eiuhiuIUHE984hgu502hd833"
    const val LOGIN_COOKIE_KEY = "_auth"
    const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36 Html5Plus"

    @Volatile
    private var runtimeUserAgent: String = USER_AGENT

    fun initRuntimeUserAgent(context: Context) {
        val ua = runCatching { WebSettings.getDefaultUserAgent(context) }
            .getOrNull()
            ?.trim()
            .orEmpty()
        if (ua.isNotBlank()) {
            runtimeUserAgent = ua
        }
    }

    fun effectiveUserAgent(): String = runtimeUserAgent

    const val ADMIN_EMAIL = "admin@chunman4.com"
    const val LATEST_ADDRESS_EMAIL = "home@chunman4.com"
    const val PERMANENT_DOMAIN = "chunman4.com"
    const val DEFAULT_VPN_URL = "https://freedoor.vip"

    val UPDATE_DOMAINS = listOf(
        "app.pwmail.vip",
        "cejhgeubcwcc.xyz",
        "wejhfguywegf.xyz",
        "dsqwigdeiwugf8734gyu.xyz",
        "dwqeuhf487tfiuwrfw.xyz"
    )

    val ALL_FORUM_BASE_URLS = listOf(
        ForumLine.INTERNATIONAL.baseUrl,
        ForumLine.DEFAULT.baseUrl
    )

    const val PATH_VUE_API = "/app/vue/api.php"
    const val PATH_FORUMLIST = "/forum.php?forumlist=1"
    const val PATH_CIRCLE = "/group.php?mod=index&page=1"
    const val PATH_FOLLOW = "/plugin.php?id=strong_follow&mod=follow"
    const val PATH_PROFILE = "/home.php?mod=space&do=profile&mycenter=1"
    const val PATH_SEARCH = "/search/s.php"
    const val PATH_LOGIN = "/member.php?mod=logging&action=login"
    const val PATH_REGISTER = "/member.php?mod=register"
    const val PATH_SIGN = "/plugin.php?id=k_misign:sign"
    const val PATH_FAVORITES = "/home.php?mod=space&do=favorite&type=all"

    fun resolveUrl(baseUrl: String, raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        return when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            trimmed.startsWith("//") -> "https:$trimmed"
            trimmed.startsWith("/") -> "${baseUrl.trimEnd('/')}$trimmed"
            else -> "${baseUrl.trimEnd('/')}/$trimmed"
        }
    }

    fun isForumHost(host: String?): Boolean {
        if (host.isNullOrBlank()) return false
        return host.contains("chunman", ignoreCase = true)
    }
}
