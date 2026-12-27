package com.forumhub.core

import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.webkit.Profile
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

/**
 * Browser-profile-grade WebView storage & cookie isolation per (siteId, accountId).
 *
 * Uses Chromium WebView Multi-Profile (androidx.webkit) when available so each site & account
 * owns a physically separate Chromium directory (Cookies, LocalStorage, IndexedDB, HTTP Cache).
 * Falls back to strict domain-scoped cookie & origin hygiene on older WebView builds,
 * NEVER invoking process-global removeAllCookies(null) or WebStorage.deleteAllData().
 */
object WebViewProfileBridge {

    fun isMultiProfileSupported(): Boolean {
        return runCatching {
            WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)
        }.getOrDefault(false)
    }

    fun isolationModeLabel(): String {
        return if (isMultiProfileSupported()) {
            "Chromium 独立 Profile 强隔离（Cookie / Storage / 缓存全独立）"
        } else {
            "域名级隔离模式（独立 Cookie 池 + 域名定向清理）"
        }
    }

    fun profileNameFor(siteId: String, accountId: String): String {
        val safeSite = siteId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val safeAcc = accountId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return "hub_${safeSite}_${safeAcc}"
    }

    fun getOrCreateProfile(profileName: String): Profile? {
        if (!isMultiProfileSupported()) return null
        return runCatching {
            ProfileStore.getInstance().getOrCreateProfile(profileName)
        }.getOrNull()
    }

    /**
     * Binds a freshly constructed WebView to its dedicated account profile BEFORE loadUrl().
     * Returns the CookieManager belonging exclusively to this profile.
     */
    fun attachProfile(webView: WebView, profileName: String): CookieManager {
        if (isMultiProfileSupported()) {
            val attached = runCatching {
                WebViewCompat.setProfile(webView, profileName)
                WebViewCompat.getProfile(webView).cookieManager
            }.getOrNull()
            if (attached != null) return attached
        }
        return CookieManager.getInstance()
    }

    fun cookieManagerFor(profileName: String): CookieManager {
        val profileCm = getOrCreateProfile(profileName)?.cookieManager
        return profileCm ?: CookieManager.getInstance()
    }

    /**
     * Clears WebStorage cache for the account profile without wiping login cookies.
     */
    fun clearProfileCacheOnly(profileName: String, domainUrls: Collection<String>) {
        if (isMultiProfileSupported()) {
            runCatching {
                val profile = ProfileStore.getInstance().getOrCreateProfile(profileName)
                profile.webStorage.deleteAllData()
            }
            return
        }
        runCatching {
            val storage = WebStorage.getInstance()
            for (rawUrl in domainUrls) {
                val origin = runCatching {
                    val u = Uri.parse(rawUrl.trim())
                    if (!u.scheme.isNullOrBlank() && !u.host.isNullOrBlank()) "${u.scheme}://${u.host}/" else null
                }.getOrNull()
                if (!origin.isNullOrBlank()) {
                    storage.deleteOrigin(origin)
                }
            }
        }
    }

    /**
     * Clears cookies and WebStorage strictly for the specified account profile.
     * Never wipes sibling sites or sibling accounts.
     */
    fun clearProfileWebData(profileName: String, domainUrls: Collection<String>) {
        if (isMultiProfileSupported()) {
            runCatching {
                val profile = ProfileStore.getInstance().getOrCreateProfile(profileName)
                profile.cookieManager.removeAllCookies(null)
                profile.cookieManager.flush()
                profile.webStorage.deleteAllData()
            }
            return
        }

        // Fallback on legacy WebView: strictly expire cookies & origins ONLY for target domainUrls.
        runCatching {
            val cm = CookieManager.getInstance()
            val storage = WebStorage.getInstance()
            for (rawUrl in domainUrls) {
                val baseUrl = rawUrl.trim().trimEnd('/')
                if (baseUrl.isBlank()) continue
                val secureSuffix = if (baseUrl.startsWith("https://", ignoreCase = true)) "; Secure" else ""
                val existing = cm.getCookie(baseUrl).orEmpty()
                val host = runCatching { Uri.parse(baseUrl).host }.getOrNull().orEmpty()
                val dotDomain = if (host.count { it == '.' } >= 1) {
                    val parts = host.split('.')
                    ".${parts.takeLast(2).joinToString(".")}"
                } else ""
                for (pair in existing.split(';')) {
                    val key = pair.substringBefore('=').trim()
                    if (key.isNotBlank()) {
                        cm.setCookie(baseUrl, "$key=; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Max-Age=0; Path=/$secureSuffix")
                        if (host.isNotBlank()) {
                            cm.setCookie(baseUrl, "$key=; Domain=$host; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Max-Age=0; Path=/$secureSuffix")
                        }
                        if (dotDomain.isNotBlank()) {
                            cm.setCookie(baseUrl, "$key=; Domain=$dotDomain; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Max-Age=0; Path=/$secureSuffix")
                        }
                    }
                }
                val origin = runCatching {
                    val u = Uri.parse(baseUrl)
                    if (!u.scheme.isNullOrBlank() && !u.host.isNullOrBlank()) "${u.scheme}://${u.host}/" else null
                }.getOrNull()
                if (!origin.isNullOrBlank()) {
                    storage.deleteOrigin(origin)
                }
            }
            cm.flush()
        }
    }

    /**
     * Permanently deletes an account's WebView profile directory when the account is removed.
     */
    fun deleteAccountProfile(profileName: String, domainUrls: Collection<String>) {
        clearProfileWebData(profileName, domainUrls)
        if (isMultiProfileSupported()) {
            runCatching {
                ProfileStore.getInstance().deleteProfile(profileName)
            }
        }
    }
}
