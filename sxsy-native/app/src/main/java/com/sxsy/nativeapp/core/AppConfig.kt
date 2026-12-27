package com.sxsy.nativeapp.core

import android.content.Context
import android.webkit.WebSettings

enum class SxsyLine(val key: String, val label: String, val desc: String, val baseUrl: String) {
    PRIMARY(
        key = "primary",
        label = "主线路 (sxsy33.com)",
        desc = "https://sxsy33.com（当前主力域名）",
        baseUrl = "https://sxsy33.com"
    ),
    BACKUP(
        key = "backup",
        label = "备用线路 (sxsy31.com)",
        desc = "https://sxsy31.com（站内公告最新备用域名）",
        baseUrl = "https://sxsy31.com"
    );

    companion object {
        fun fromKey(key: String?): SxsyLine =
            entries.firstOrNull { it.key == key } ?: PRIMARY
    }
}

enum class AppThemeMode(
    val key: String,
    val label: String,
    val webPaletteKey: String
) {
    SYSTEM("system", "跟随系统", "ocean"),
    OCEAN("ocean", "海蓝", "ocean"),
    EMERALD("emerald", "森林绿", "emerald"),
    LAVENDER("lavender", "薰衣紫", "lavender"),
    ROSE("rose", "玫瑰红", "rose"),
    SUNSET("sunset", "暖阳橙", "sunset"),
    SEPIA("sepia", "护眼纸", "sunset"),
    NIGHT("night", "暗夜", "night");

    companion object {
        fun fromKey(key: String?): AppThemeMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

object AppConfig {
    const val LOGIN_COOKIE_KEY = "_auth"
    const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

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

    val ALL_FORUM_BASE_URLS = listOf(
        SxsyLine.PRIMARY.baseUrl,
        SxsyLine.BACKUP.baseUrl
    )

    const val PATH_HOME = "/forum.php?mobile=2"
    const val PATH_FORUMLIST = "/forum.php?forumlist=1&mobile=2"
    const val PATH_COLLECTION = "/forum.php?mod=collection&mobile=2"
    const val PATH_COLLECTION_ALL = "/forum.php?mod=collection&op=all&mobile=2"
    const val PATH_COLLECTION_MY = "/forum.php?mod=collection&op=my&mobile=2"
    const val PATH_FEED_ALL = "/home.php?mod=space&do=home&view=all&mobile=2"
    const val PATH_FEED_WE = "/home.php?mod=space&do=home&view=we&mobile=2"
    const val PATH_FEED_ME = "/home.php?mod=space&do=home&view=me&mobile=2"
    const val PATH_PROFILE = "/home.php?mod=space&do=profile&mycenter=1&mobile=2"
    const val PATH_FAVORITES = "/home.php?mod=space&do=favorite&view=me&type=thread&mobile=2"
    const val PATH_MY_THREADS = "/home.php?mod=space&do=thread&view=me&mobile=2"
    const val PATH_NOTICE = "/home.php?mod=space&do=notice&mobile=2"
    const val PATH_PM = "/home.php?mod=space&do=pm&mobile=2"
    const val PATH_SEARCH = "/search.php?mod=forum&mobile=2"
    const val PATH_SEARCH_ADV = "/search.php?mod=forum&adv=yes&mobile=2"
    const val PATH_LOGIN = "/member.php?mod=logging&action=login&mobile=2"
    const val PATH_REGISTER = "/member.php?mod=reg&mobile=2"
    const val PATH_SIGNIN = "/plugin.php?id=sx_signin:index"
    const val PATH_SIGNIN_AJAX = "/plugin.php?id=sx_signin:ajax"
    const val PATH_NEW_POST = "/forum.php?mod=misc&action=nav&mobile=2"
    const val PATH_TASK = "/home.php?mod=task&mobile=2"
    const val PATH_CREDIT_BUY = "/home.php?mod=spacecp&ac=credit&op=buy&mobile=2"
    const val PATH_CREDIT_LOG = "/home.php?mod=spacecp&ac=credit&op=log&mobile=2"
    const val PATH_FIND = "/forum.php?mod=find&mobile=2"
    const val PATH_MEDAL = "/home.php?mod=medal&mobile=2"
    const val PATH_DARKROOM = "/forum.php?mod=misc&action=showdarkroom&mobile=2"

    fun resolveUrl(baseUrl: String, raw: String): String {
        val cleaned = raw.trim()
            .replace("\u00AChumb", "&nothumb")
            .replace("&amp;", "&")
        if (cleaned.isEmpty()) return ""
        val cleanBase = baseUrl.trimEnd('/')
        return when {
            cleaned.startsWith("http://") || cleaned.startsWith("https://") -> cleaned
            cleaned.startsWith("//") -> "https:$cleaned"
            cleaned.startsWith("./") -> "$cleanBase/${cleaned.removePrefix("./")}"
            cleaned.startsWith("/") -> "$cleanBase$cleaned"
            else -> "$cleanBase/$cleaned"
        }
    }

    fun isForumHost(host: String?): Boolean {
        if (host.isNullOrBlank()) return false
        return host.contains("sxsy", ignoreCase = true)
    }

    fun isDefaultNoAvatar(url: String): Boolean {
        return url.isBlank() || url.contains("noavatar", ignoreCase = true)
    }
}
